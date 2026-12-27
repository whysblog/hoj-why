package top.hcode.hoj.controller.oj;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.mapper.UserWhiteboardMapper;
import top.hcode.hoj.pojo.entity.common.UserWhiteboard;
import top.hcode.hoj.shiro.AccountProfile;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/whiteboard")
@RequiresAuthentication
public class WhiteboardController {

    @Resource
    private UserWhiteboardMapper userWhiteboardMapper;

    private String currentUid() {
        AccountProfile p = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        return p == null ? null : p.getUid();
    }

    @GetMapping("/list")
    public CommonResult<List<UserWhiteboard>> list() {
        String uid = currentUid();
        List<UserWhiteboard> list = userWhiteboardMapper.selectList(
                new QueryWrapper<UserWhiteboard>()
                        .select("id", "uid", "title", "gmt_create", "gmt_modified")
                        .eq("uid", uid)
                        .orderByDesc("gmt_modified", "id")
                        .last("limit 100"));
        return CommonResult.successResponse(list);
    }

    @GetMapping("/{id}")
    public CommonResult<UserWhiteboard> detail(@PathVariable Long id) {
        String uid = currentUid();
        UserWhiteboard wb = userWhiteboardMapper.selectById(id);
        if (wb == null || !uid.equals(wb.getUid())) {
            return CommonResult.errorResponse("画板不存在或无权访问", ResultStatus.FORBIDDEN);
        }
        return CommonResult.successResponse(wb);
    }

    @PostMapping("/save")
    public CommonResult<UserWhiteboard> save(@RequestBody Map<String, Object> body) {
        String uid = currentUid();
        Long id = body.get("id") == null || "".equals(String.valueOf(body.get("id")))
                ? null : Long.valueOf(String.valueOf(body.get("id")));
        String title = body.get("title") == null ? "未命名画板" : String.valueOf(body.get("title")).trim();
        if (title.isEmpty()) title = "未命名画板";
        if (title.length() > 120) title = title.substring(0, 120);
        String sceneData = body.get("sceneData") == null ? "{}" : String.valueOf(body.get("sceneData"));

        if (id != null) {
            UserWhiteboard exist = userWhiteboardMapper.selectById(id);
            if (exist == null || !uid.equals(exist.getUid())) {
                return CommonResult.errorResponse("画板不存在或无权修改", ResultStatus.FORBIDDEN);
            }
            exist.setTitle(title).setSceneData(sceneData);
            userWhiteboardMapper.updateById(exist);
            return CommonResult.successResponse(exist);
        } else {
            UserWhiteboard wb = new UserWhiteboard()
                    .setUid(uid)
                    .setTitle(title)
                    .setSceneData(sceneData);
            userWhiteboardMapper.insert(wb);
            return CommonResult.successResponse(wb);
        }
    }

    @DeleteMapping("/{id}")
    public CommonResult<Void> delete(@PathVariable Long id) {
        String uid = currentUid();
        UserWhiteboard wb = userWhiteboardMapper.selectById(id);
        if (wb == null || !uid.equals(wb.getUid())) {
            return CommonResult.errorResponse("画板不存在或无权删除", ResultStatus.FORBIDDEN);
        }
        userWhiteboardMapper.deleteById(id);
        return CommonResult.successResponse("已删除");
    }
}
