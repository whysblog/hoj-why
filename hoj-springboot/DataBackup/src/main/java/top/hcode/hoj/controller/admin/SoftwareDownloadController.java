package top.hcode.hoj.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.dao.common.SoftwareDownloadEntityService;
import top.hcode.hoj.pojo.entity.common.SoftwareDownload;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;

@RestController
@RequestMapping("/api")
public class SoftwareDownloadController {

    private static final String SOFTWARE_DIR = "/hoj/file/software";

    @Resource
    private SoftwareDownloadEntityService softwareService;

    @GetMapping("/software/list")
    @AnonApi
    public CommonResult<List<SoftwareDownload>> publicList() {
        return CommonResult.successResponse(
                softwareService.list(new QueryWrapper<SoftwareDownload>()
                        .eq("status", true).orderByAsc("`rank`").orderByDesc("id"))
        );
    }

    /** 下载软件并累加下载次数：本地文件流式输出，外链则 302 跳转 */
    @GetMapping("/software/download/{id}")
    @AnonApi
    public void download(@PathVariable Long id, HttpServletResponse response) throws IOException {
        SoftwareDownload sw = softwareService.getById(id);
        if (sw == null || !Boolean.TRUE.equals(sw.getStatus()) || sw.getFileUrl() == null) {
            response.setStatus(404);
            return;
        }
        softwareService.update(new UpdateWrapper<SoftwareDownload>()
                .eq("id", id).setSql("downloads = downloads + 1"));

        String url = sw.getFileUrl().trim();
        if (url.startsWith("local:")) {
            String stored = url.substring(6);
            if (stored.contains("..") || stored.contains("/") || stored.contains("\\")) {
                response.setStatus(400);
                return;
            }
            File f = new File(SOFTWARE_DIR, stored);
            if (!f.exists() || !f.isFile()) {
                response.setStatus(404);
                return;
            }
            String dlName = (sw.getFileName() != null && !sw.getFileName().isEmpty()) ? sw.getFileName() : stored;
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment; filename=\"" + URLEncoder.encode(dlName, "UTF-8").replace("+", "%20") + "\"");
            response.setHeader("Content-Length", String.valueOf(f.length()));
            try (InputStream in = new FileInputStream(f); OutputStream out = response.getOutputStream()) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                out.flush();
            } catch (IOException ignored) {
            }
        } else {
            response.sendRedirect(url);
        }
    }

    @GetMapping("/admin/software/list")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<List<SoftwareDownload>> adminList() {
        return CommonResult.successResponse(
                softwareService.list(new QueryWrapper<SoftwareDownload>().orderByAsc("`rank`").orderByDesc("id"))
        );
    }

    @PostMapping("/admin/software")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<SoftwareDownload> save(@RequestBody SoftwareDownload item) {
        if (item.getName() == null || item.getName().trim().isEmpty()) {
            return CommonResult.errorResponse("软件名称不能为空");
        }
        if (item.getFileUrl() == null || item.getFileUrl().trim().isEmpty()) {
            return CommonResult.errorResponse("请先上传软件文件或填写下载链接");
        }
        if (item.getStatus() == null) item.setStatus(true);
        if (item.getRank() == null) item.setRank(0);
        if (item.getDownloads() == null) item.setDownloads(0);
        if (!softwareService.saveOrUpdate(item)) {
            return CommonResult.errorResponse("保存失败");
        }
        return CommonResult.successResponse(item);
    }

    @DeleteMapping("/admin/software")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<Void> delete(@RequestParam Long id) {
        SoftwareDownload sw = softwareService.getById(id);
        if (sw != null && sw.getFileUrl() != null && sw.getFileUrl().startsWith("local:")) {
            String stored = sw.getFileUrl().substring(6);
            if (!stored.contains("..") && !stored.contains("/") && !stored.contains("\\")) {
                new File(SOFTWARE_DIR, stored).delete();
            }
        }
        softwareService.removeById(id);
        return CommonResult.successResponse();
    }

    @PostMapping("/admin/software/upload")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) return CommonResult.errorResponse("文件为空");
            String orig = file.getOriginalFilename() == null ? "software.bin" : file.getOriginalFilename();
            int dot = orig.lastIndexOf('.');
            String ext = dot < 0 ? "bin" : orig.substring(dot + 1).toLowerCase();
            File dir = new File(SOFTWARE_DIR);
            if (!dir.exists() && !dir.mkdirs()) return CommonResult.errorResponse("创建存储目录失败");
            String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            file.transferTo(new File(dir, stored));
            Map<String, Object> res = new HashMap<>();
            res.put("fileUrl", "local:" + stored);
            res.put("fileName", orig);
            res.put("fileSize", file.getSize());
            return CommonResult.successResponse(res);
        } catch (Exception e) {
            return CommonResult.errorResponse("上传失败: " + e.getMessage());
        }
    }
}
