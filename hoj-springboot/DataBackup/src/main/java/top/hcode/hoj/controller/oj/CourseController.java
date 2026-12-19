package top.hcode.hoj.controller.oj;

import cn.hutool.json.JSONObject;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.exception.StatusForbiddenException;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.manager.course.CourseManager;
import top.hcode.hoj.pojo.entity.course.CourseLesson;
import top.hcode.hoj.pojo.vo.ProblemVO;

import javax.annotation.Resource;
import java.util.List;

@RestController
@RequestMapping("/api/course")
public class CourseController {

    @Resource private CourseManager courseManager;

    @GetMapping("/list")
    @AnonApi
    public CommonResult<List<JSONObject>> list(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String level) {
        return CommonResult.successResponse(courseManager.getCourseList(keyword, level));
    }

    @GetMapping("/detail")
    @AnonApi
    public CommonResult<JSONObject> detail(@RequestParam Long cid) {
        try { return CommonResult.successResponse(courseManager.getCourseDetail(cid)); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @PostMapping("/enroll")
    @RequiresAuthentication
    public CommonResult<Void> enroll(@RequestParam Long cid) {
        try { courseManager.enroll(cid); return CommonResult.successResponse(); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
        catch (StatusForbiddenException e) { return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN); }
    }

    @PostMapping("/redeem")
    @RequiresAuthentication
    public CommonResult<JSONObject> redeem(@RequestBody java.util.Map<String, String> body) {
        try { return CommonResult.successResponse(courseManager.redeem(body == null ? null : body.get("code"))); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
    }

    @GetMapping("/my")
    @RequiresAuthentication
    public CommonResult<List<JSONObject>> my() {
        return CommonResult.successResponse(courseManager.getMyCourses());
    }

    @GetMapping("/lesson")
    @RequiresAuthentication
    public CommonResult<CourseLesson> lesson(@RequestParam Long lid) {
        try { return CommonResult.successResponse(courseManager.getLesson(lid)); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
        catch (StatusForbiddenException e) { return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN); }
    }

    @GetMapping("/lesson/problems")
    @RequiresAuthentication
    public CommonResult<List<ProblemVO>> problems(@RequestParam Long lid) {
        try { return CommonResult.successResponse(courseManager.getLessonProblems(lid)); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
        catch (StatusForbiddenException e) { return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN); }
    }

    @PostMapping("/lesson/finish")
    @RequiresAuthentication
    public CommonResult<Void> finish(@RequestParam Long lid) {
        try { courseManager.finishLesson(lid); return CommonResult.successResponse(); }
        catch (StatusFailException e) { return CommonResult.errorResponse(e.getMessage()); }
        catch (StatusForbiddenException e) { return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN); }
    }

    /**
     * 视频分段流式传输 (HTTP 206 Partial Content)。
     * 当浏览器发送开放式 Range (如 bytes=0-) 时，单次响应限制为 1MB，
     * 避免低带宽服务器一次性推送整文件导致卡顿与拖拽缓慢。
     */
    @GetMapping("/video/{filename:.+}")
    @AnonApi
    public void streamVideo(@PathVariable String filename,
                            @RequestHeader(value = "Range", required = false) String rangeHeader,
                            javax.servlet.http.HttpServletResponse response) throws java.io.IOException {
        if (filename == null || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            response.setStatus(400);
            return;
        }
        java.io.File file = new java.io.File(top.hcode.hoj.utils.Constants.File.COURSE_FILE_FOLDER.getPath(), filename);
        if (!file.exists() || !file.isFile()) {
            response.setStatus(404);
            return;
        }
        long fileLen = file.length();
        long chunkSize = 1024L * 1024L; // 1MB per segment
        long start = 0;
        long end = Math.min(fileLen - 1, chunkSize - 1);

        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String[] parts = rangeHeader.substring(6).split("-", 2);
            try {
                if (!parts[0].isEmpty()) start = Long.parseLong(parts[0].trim());
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    end = Math.min(Long.parseLong(parts[1].trim()), fileLen - 1);
                } else {
                    end = Math.min(start + chunkSize - 1, fileLen - 1);
                }
            } catch (NumberFormatException ignored) {
                response.setStatus(416);
                return;
            }
        }
        if (start >= fileLen || start > end) {
            response.setHeader("Content-Range", "bytes */" + fileLen);
            response.setStatus(416);
            return;
        }

        long contentLen = end - start + 1;
        String lower = filename.toLowerCase();
        String contentType = lower.endsWith(".webm") ? "video/webm"
                : (lower.endsWith(".mov") ? "video/quicktime" : "video/mp4");

        response.setStatus(206);
        response.setContentType(contentType);
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileLen);
        response.setHeader("Content-Length", String.valueOf(contentLen));
        response.setHeader("Cache-Control", "public, max-age=3600");

        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "r");
             java.io.OutputStream out = response.getOutputStream()) {
            raf.seek(start);
            byte[] buf = new byte[64 * 1024];
            long remaining = contentLen;
            while (remaining > 0) {
                int read = raf.read(buf, 0, (int) Math.min(buf.length, remaining));
                if (read == -1) break;
                out.write(buf, 0, read);
                remaining -= read;
            }
            out.flush();
        } catch (java.io.IOException ignored) {
            // Client aborted connection while seeking/closing player
        }
    }

    /**
     * HLS 切片流访问接口 (.m3u8 + .ts)。
     * 每个 .ts 约 300-500KB，单次直传，抗晚高峰高丢包。
     */
    @GetMapping("/hls/{id}/{file:.+}")
    @AnonApi
    public void streamHls(@PathVariable String id,
                          @PathVariable String file,
                          javax.servlet.http.HttpServletResponse response) throws java.io.IOException {
        if (id == null || file == null
                || id.contains("..") || id.contains("/") || id.contains("\\")
                || file.contains("..") || file.contains("/") || file.contains("\\")) {
            response.setStatus(400);
            return;
        }
        java.io.File target = new java.io.File(
                top.hcode.hoj.utils.Constants.File.COURSE_FILE_FOLDER.getPath() + "/hls/" + id, file);
        if (!target.exists() || !target.isFile()) {
            response.setStatus(404);
            return;
        }
        String lower = file.toLowerCase();
        if (lower.endsWith(".m3u8")) {
            response.setContentType("application/vnd.apple.mpegurl");
            response.setHeader("Cache-Control", "no-cache");
        } else if (lower.endsWith(".ts")) {
            response.setContentType("video/mp2t");
            response.setHeader("Cache-Control", "public, max-age=86400");
        } else {
            response.setStatus(403);
            return;
        }
        response.setHeader("Content-Length", String.valueOf(target.length()));
        try (java.io.InputStream in = new java.io.FileInputStream(target);
             java.io.OutputStream out = response.getOutputStream()) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        } catch (java.io.IOException ignored) {
        }
    }
}