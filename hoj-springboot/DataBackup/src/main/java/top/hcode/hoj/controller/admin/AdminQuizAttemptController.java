package top.hcode.hoj.controller.admin;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.dao.group.GroupEntityService;
import top.hcode.hoj.dao.group.GroupMemberEntityService;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.mapper.QuizAttemptMapper;
import top.hcode.hoj.pojo.entity.group.Group;
import top.hcode.hoj.pojo.entity.group.GroupMember;
import top.hcode.hoj.pojo.entity.quiz.QuizAttempt;
import top.hcode.hoj.pojo.entity.user.UserInfo;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/quiz/attempts")
@RequiresAuthentication
@RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
public class AdminQuizAttemptController {

    @Resource private QuizAttemptMapper quizAttemptMapper;
    @Resource private GroupEntityService groupEntityService;
    @Resource private GroupMemberEntityService groupMemberEntityService;
    @Resource private UserInfoEntityService userInfoEntityService;

    @GetMapping("/groups")
    public CommonResult<List<Group>> groups(@RequestParam(required = false) String keyword) {
        return CommonResult.successResponse(groupEntityService.list(
                new QueryWrapper<Group>()
                        .like(keyword != null && !keyword.trim().isEmpty(), "name", keyword.trim())
                        .orderByDesc("id").last("limit 100")
        ));
    }

    @GetMapping("")
    public CommonResult<JSONObject> list(
            @RequestParam(defaultValue = "1") Integer currentPage,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) Long gid,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String keyword) {

        Set<String> allowedUids = null;
        if (gid != null) {
            List<GroupMember> gms = groupMemberEntityService.list(
                    new QueryWrapper<GroupMember>().eq("gid", gid).ge("auth", 3));
            allowedUids = gms.stream().map(GroupMember::getUid).collect(Collectors.toSet());
            if (allowedUids.isEmpty()) {
                return CommonResult.successResponse(new JSONObject().set("records", Collections.emptyList()).set("total", 0));
            }
        }

        Set<String> kwUids = null;
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            List<UserInfo> matchedUsers = userInfoEntityService.list(new QueryWrapper<UserInfo>()
                    .like("username", kw).or().like("realname", kw).or().like("nickname", kw)
                    .last("limit 200"));
            kwUids = matchedUsers.stream().map(UserInfo::getUuid).collect(Collectors.toSet());
        }

        QueryWrapper<QuizAttempt> qw = new QueryWrapper<>();
        if (allowedUids != null) qw.in("uid", allowedUids);
        if (kind != null && !kind.isEmpty() && !"all".equalsIgnoreCase(kind)) qw.eq("kind", kind);
        if (!kw.isEmpty()) {
            final Set<String> finalKwUids = kwUids;
            qw.and(w -> {
                w.like("title", kw);
                if (finalKwUids != null && !finalKwUids.isEmpty()) {
                    w.or().in("uid", finalKwUids);
                }
            });
        }
        qw.orderByDesc("id");

        IPage<QuizAttempt> page = quizAttemptMapper.selectPage(new Page<>(currentPage, limit), qw);
        Set<String> uids = page.getRecords().stream().map(QuizAttempt::getUid).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, UserInfo> userMap = new HashMap<>();
        if (!uids.isEmpty()) {
            for (UserInfo u : userInfoEntityService.list(new QueryWrapper<UserInfo>().in("uuid", uids))) {
                userMap.put(u.getUuid(), u);
            }
        }

        List<JSONObject> records = new ArrayList<>();
        for (QuizAttempt a : page.getRecords()) {
            UserInfo u = userMap.get(a.getUid());
            records.add(new JSONObject()
                    .set("id", a.getId())
                    .set("uid", a.getUid())
                    .set("username", u == null ? a.getUid() : u.getUsername())
                    .set("realname", u == null ? "" : (u.getRealname() == null ? "" : u.getRealname()))
                    .set("kind", a.getKind())
                    .set("resourceId", a.getResourceId())
                    .set("title", a.getTitle())
                    .set("score", a.getScore())
                    .set("maxScore", a.getMaxScore())
                    .set("correctCount", a.getCorrectCount())
                    .set("questionCount", a.getQuestionCount())
                    .set("gmtCreate", a.getGmtCreate()));
        }
        return CommonResult.successResponse(new JSONObject().set("records", records).set("total", page.getTotal()));
    }
}
