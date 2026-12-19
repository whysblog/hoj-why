package top.hcode.hoj.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.dao.common.PopupAnnouncementEntityService;
import top.hcode.hoj.pojo.entity.common.PopupAnnouncement;

import javax.annotation.Resource;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PopupAnnouncementController {

    @Resource
    private PopupAnnouncementEntityService popupService;

    /** 获取当前最新一条启用中的登录弹窗公告 */
    @GetMapping("/popup-announcement/active")
    @AnonApi
    public CommonResult<PopupAnnouncement> active() {
        PopupAnnouncement latest = popupService.getOne(
                new QueryWrapper<PopupAnnouncement>().eq("enabled", true).orderByDesc("id").last("limit 1"),
                false
        );
        return CommonResult.successResponse(latest);
    }

    @GetMapping("/admin/popup-announcement/list")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<List<PopupAnnouncement>> list() {
        return CommonResult.successResponse(
                popupService.list(new QueryWrapper<PopupAnnouncement>().orderByDesc("id"))
        );
    }

    @PostMapping("/admin/popup-announcement")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<PopupAnnouncement> save(@RequestBody PopupAnnouncement item) {
        if (item.getTitle() == null || item.getTitle().trim().isEmpty()) {
            return CommonResult.errorResponse("弹窗公告标题不能为空");
        }
        if (item.getEnabled() == null) item.setEnabled(true);
        if (!popupService.saveOrUpdate(item)) {
            return CommonResult.errorResponse("保存失败");
        }
        return CommonResult.successResponse(item);
    }

    @DeleteMapping("/admin/popup-announcement")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin"}, logical = Logical.OR)
    public CommonResult<Void> delete(@RequestParam Long id) {
        popupService.removeById(id);
        return CommonResult.successResponse();
    }
}
