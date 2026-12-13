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
@RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
public class AdminCourseController {

    @Resource private AdminCourseManager manager;

    @GetMapping("/list")
    public CommonResult<List<Course>> list() { return CommonResult.successResponse(manager.list()); }

    @PostMapping("")
    public CommonResult<Course> save(@RequestBody Course c) {
        try { return CommonResult.successResponse(manager.save(c)); }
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
            String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            file.transferTo(new java.io.File(dir, name));
            Map<String, String> res = new HashMap<>();
            String prefix = "video".equals(kind) ? "/api/course/video/" : top.hcode.hoj.utils.Constants.File.FILE_API.getPath();
            res.put("url", prefix + name);
            res.put("name", orig);
            res.put("size", String.valueOf(file.getSize()));
            return CommonResult.successResponse(res);
        } catch (Exception e) {
            return CommonResult.errorResponse("上传失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/member")
    public CommonResult<Void> revoke(@RequestParam Long cid, @RequestParam String uid) {
        manager.revoke(cid, uid); return CommonResult.successResponse();
    }
}