package top.hcode.hoj.controller.admin;

import cn.hutool.json.JSONObject;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.manager.course.AdminCourseManager;
import top.hcode.hoj.pojo.entity.course.Course;

import javax.annotation.Resource;
import java.util.*;

@RestController
@RequestMapping("/api/admin/course")
@RequiresAuthentication
@RequiresRoles(value = {"root", "admin", "problem_admin", "course_admin"}, logical = Logical.OR)
public class AdminCourseController {

    @Resource private AdminCourseManager manager;
    @Resource private top.hcode.hoj.dao.course.CourseLessonEntityService lessonEntityService;
    private static final java.util.concurrent.ExecutorService HLS_POOL =
            java.util.concurrent.Executors.newFixedThreadPool(4);

    @GetMapping("/list")
    public CommonResult<List<Course>> list() { return CommonResult.successResponse(manager.list()); }

    @PostMapping("")
    public CommonResult<Course> save(@RequestBody Course c) {
        try { return CommonResult.successResponse(manager.save(c)); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @PostMapping("/status")
    public CommonResult<Void> status(@RequestParam Long cid, @RequestParam boolean online) {
        try { manager.setStatus(cid, online); return CommonResult.successResponse(); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @PostMapping("/review")
    @RequiresRoles("root")
    public CommonResult<Void> review(@RequestParam Long cid, @RequestParam Long version,
                                     @RequestParam boolean approve) {
        try { manager.review(cid, version, approve); return CommonResult.successResponse(); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @DeleteMapping("")
    public CommonResult<Void> delete(@RequestParam Long cid) { manager.delete(cid); return CommonResult.successResponse(); }

    @GetMapping("/outline")
    public CommonResult<JSONObject> outline(@RequestParam Long cid) { return CommonResult.successResponse(manager.getOutline(cid)); }

    @PostMapping("/outline")
    public CommonResult<Void> saveOutline(@RequestParam Long cid, @RequestBody List<Map<String, Object>> sections) {
        try { manager.saveOutline(cid, sections); return CommonResult.successResponse(); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @GetMapping("/members")
    public CommonResult<List<JSONObject>> members(@RequestParam Long cid) { return CommonResult.successResponse(manager.members(cid)); }

    /** body: {cid, usernames:[...], expireTime:"yyyy-MM-dd HH:mm:ss"(可空)} */
    @PostMapping("/assign")
    public CommonResult<JSONObject> assign(@RequestBody Map<String, Object> body) {
        try {
            @SuppressWarnings("unchecked") List<String> names = (List<String>) body.get("usernames");
            Date exp = null;
            Object e = body.get("expireTime");
            if (e != null && !String.valueOf(e).isEmpty()) {
                exp = cn.hutool.core.date.DateUtil.parse(String.valueOf(e));
            }
            return CommonResult.successResponse(manager.assign(Long.valueOf(String.valueOf(body.get("cid"))), names, exp));
        } catch (StatusFailException ex) { return CommonResult.errorResponse(ex.getMessage()); }
    }

    @GetMapping("/trainings")
    public CommonResult<List<top.hcode.hoj.pojo.entity.training.Training>> trainings(@RequestParam(required = false) String keyword) {
        return CommonResult.successResponse(manager.listTrainings(keyword));
    }

    /** body: {title, description} 为课时新建题单 */
    @PostMapping("/training")
    public CommonResult<top.hcode.hoj.pojo.entity.training.Training> createTraining(@RequestBody Map<String, String> body) {
        try {
            top.hcode.hoj.pojo.entity.training.Training t = manager.createTraining(body.get("title"), body.get("description"));
            t.setPrivatePwd(null);
            return CommonResult.successResponse(t);
        } catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    /**
     * 课程素材上传(视频/课件等)。文件以随机文件名保存,返回可直接访问的 url。
     * 限制:视频 mp4/webm/mov/m4v,资源 pdf/zip/office/图片/文本等,禁止可执行脚本类型。
     */
    @PostMapping("/upload")
    public CommonResult<Map<String, String>> upload(@RequestParam("file") org.springframework.web.multipart.MultipartFile file,
                                                    @RequestParam(value = "kind", defaultValue = "file") String kind) {
        try {
            String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
            int dot = orig.lastIndexOf('.');
            String ext = dot < 0 ? "" : orig.substring(dot + 1).toLowerCase();
            Set<String> video = new HashSet<>(Arrays.asList("mp4", "webm", "mov", "m4v"));
            Set<String> other = new HashSet<>(Arrays.asList("pdf", "zip", "rar", "7z", "doc", "docx", "ppt", "pptx",
                    "xls", "xlsx", "txt", "md", "png", "jpg", "jpeg", "gif", "cpp", "py", "java", "in", "out"));
            boolean ok = "video".equals(kind) ? video.contains(ext) : (other.contains(ext) || video.contains(ext));
            if (!ok) return CommonResult.errorResponse("不支持的文件类型: ." + ext);
            if (file.isEmpty()) return CommonResult.errorResponse("文件为空");
            java.io.File dir = new java.io.File(top.hcode.hoj.utils.Constants.File.COURSE_FILE_FOLDER.getPath());
            if (!dir.exists() && !dir.mkdirs()) return CommonResult.errorResponse("创建存储目录失败");
            String id = UUID.randomUUID().toString().replace("-", "");
            String name = id + "." + ext;
            java.io.File saved = new java.io.File(dir, name);
            file.transferTo(saved);
            Map<String, String> res = new HashMap<>();
            String prefix = "video".equals(kind) ? "/api/course/video/" : top.hcode.hoj.utils.Constants.File.FILE_API.getPath();
            String url = prefix + name;
            res.put("url", url);
            res.put("name", orig);
            res.put("size", String.valueOf(file.getSize()));
            if ("video".equals(kind)) {
                triggerHlsTranscode(saved, dir, id, url);
            }
            return CommonResult.successResponse(res);
        } catch (Exception e) {
            return CommonResult.errorResponse("上传失败: " + e.getMessage());
        }
    }

    /**
     * 后台异步用 ffmpeg 将上传的视频压码率(720p ~1Mbps)并切为 4 秒 HLS (.m3u8 + .ts)。
     * 转码完成后自动将绑定了原 video_url 的课时切换为 .m3u8。
     */
    private void triggerHlsTranscode(java.io.File input, java.io.File baseDir, String id, String oldUrl) {
        HLS_POOL.submit(() -> {
            try {
                java.io.File hlsDir = new java.io.File(baseDir, "hls/" + id);
                if (!hlsDir.exists() && !hlsDir.mkdirs()) return;
                java.io.File m3u8 = new java.io.File(hlsDir, "index.m3u8");
                ProcessBuilder pb = new ProcessBuilder(
                        "ffmpeg", "-y", "-i", input.getAbsolutePath(),
                        "-vf", "scale='min(1280,iw)':-2",
                        "-c:v", "libx264", "-preset", "ultrafast", "-threads", "8", "-crf", "26",
                        "-g", "96", "-keyint_min", "96", "-sc_threshold", "0",
                        "-maxrate", "1200k", "-bufsize", "2400k",
                        "-c:a", "aac", "-b:a", "96k",
                        "-max_muxing_queue_size", "4096",
                        "-hls_time", "4", "-hls_list_size", "0",
                        "-hls_segment_filename", new java.io.File(hlsDir, "seg_%04d.ts").getAbsolutePath(),
                        m3u8.getAbsolutePath()
                );
                pb.redirectErrorStream(true);
                Process p = pb.start();
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))) {
                    while (br.readLine() != null) { /* drain output */ }
                }
                if (p.waitFor() == 0 && m3u8.exists()) {
                    String hlsUrl = "/api/course/hls/" + id + "/index.m3u8";
                    lessonEntityService.update(
                            new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<top.hcode.hoj.pojo.entity.course.CourseLesson>()
                                    .eq("video_url", oldUrl)
                                    .set("video_url", hlsUrl)
                    );
                    input.delete();
                }
            } catch (Exception ignored) {
            }
        });
    }

    @DeleteMapping("/member")
    public CommonResult<Void> revoke(@RequestParam Long cid, @RequestParam String uid) {
        manager.revoke(cid, uid); return CommonResult.successResponse();
    }

    @GetMapping("/collaborators")
    public CommonResult<List<JSONObject>> collaborators(@RequestParam Long cid) {
        return CommonResult.successResponse(manager.collaborators(cid));
    }

    /** body: {cid, usernames:[...]} 分享给视频课程管理员(仅修改权限,无删除权限) */
    @PostMapping("/share")
    public CommonResult<JSONObject> share(@RequestBody Map<String, Object> body) {
        try {
            @SuppressWarnings("unchecked") List<String> names = (List<String>) body.get("usernames");
            return CommonResult.successResponse(manager.share(Long.valueOf(String.valueOf(body.get("cid"))), names));
        } catch (StatusFailException ex) { return CommonResult.errorResponse(ex.getMessage()); }
    }

    @DeleteMapping("/collaborator")
    public CommonResult<Void> unshare(@RequestParam Long cid, @RequestParam String uid) {
        manager.unshare(cid, uid); return CommonResult.successResponse();
    }

    @GetMapping("/redeem-codes")
    public CommonResult<List<top.hcode.hoj.pojo.entity.course.CourseRedeemCode>> redeemCodes(@RequestParam Long cid) {
        return CommonResult.successResponse(manager.listRedeemCodes(cid));
    }

    /** body: {cid, count, maxUses, expireDays, codeExpireTime} */
    @PostMapping("/redeem-codes")
    public CommonResult<List<top.hcode.hoj.pojo.entity.course.CourseRedeemCode>> generateRedeemCodes(@RequestBody Map<String, Object> body) {
        try {
            Long cid = Long.valueOf(String.valueOf(body.get("cid")));
            Integer count = body.get("count") == null ? 1 : Integer.valueOf(String.valueOf(body.get("count")));
            Integer maxUses = body.get("maxUses") == null ? 1 : Integer.valueOf(String.valueOf(body.get("maxUses")));
            Integer expireDays = (body.get("expireDays") == null || "".equals(body.get("expireDays"))) ? null : Integer.valueOf(String.valueOf(body.get("expireDays")));
            Date codeExp = (body.get("codeExpireTime") == null || "".equals(body.get("codeExpireTime"))) ? null : cn.hutool.core.date.DateUtil.parse(String.valueOf(body.get("codeExpireTime")));
            return CommonResult.successResponse(manager.generateRedeemCodes(cid, count, maxUses, expireDays, codeExp));
        } catch (StatusFailException ex) { return CommonResult.errorResponse(ex.getMessage()); }
    }

    @DeleteMapping("/redeem-code")
    public CommonResult<Void> deleteRedeemCode(@RequestParam Long id) {
        try { manager.deleteRedeemCode(id); return CommonResult.successResponse(); }
        catch (StatusFailException ex) { return CommonResult.errorResponse(ex.getMessage()); }
    }

    @GetMapping("/groups")
    public CommonResult<List<top.hcode.hoj.pojo.entity.group.Group>> searchGroups(@RequestParam(required = false) String keyword) {
        return CommonResult.successResponse(manager.searchGroups(keyword));
    }

    @GetMapping("/course-groups")
    public CommonResult<List<JSONObject>> courseGroups(@RequestParam Long cid) {
        return CommonResult.successResponse(manager.listCourseGroups(cid));
    }

    /** body: {cid, gid, expireTime} 将整个团队赋予课程学习权限 */
    @PostMapping("/assign-group")
    public CommonResult<Void> assignGroup(@RequestBody Map<String, Object> body) {
        try {
            Long cid = Long.valueOf(String.valueOf(body.get("cid")));
            Long gid = Long.valueOf(String.valueOf(body.get("gid")));
            Date exp = (body.get("expireTime") == null || "".equals(body.get("expireTime"))) ? null : cn.hutool.core.date.DateUtil.parse(String.valueOf(body.get("expireTime")));
            manager.assignGroup(cid, gid, exp);
            return CommonResult.successResponse();
        } catch (StatusFailException ex) { return CommonResult.errorResponse(ex.getMessage()); }
    }

    @DeleteMapping("/course-group")
    public CommonResult<Void> revokeGroup(@RequestParam Long cid, @RequestParam Long gid) {
        manager.revokeGroup(cid, gid); return CommonResult.successResponse();
    }
}