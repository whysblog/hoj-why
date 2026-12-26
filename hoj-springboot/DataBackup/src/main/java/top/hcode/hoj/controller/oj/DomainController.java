package top.hcode.hoj.controller.oj;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.domain.DomainContext;
import top.hcode.hoj.common.domain.DomainPermissionService;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.dao.problem.ProblemEntityService;
import top.hcode.hoj.dao.training.TrainingEntityService;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.mapper.DomainMapper;
import top.hcode.hoj.mapper.DomainMemberMapper;
import top.hcode.hoj.mapper.DomainResourceRefMapper;
import top.hcode.hoj.pojo.entity.domain.Domain;
import top.hcode.hoj.pojo.entity.domain.DomainMember;
import top.hcode.hoj.pojo.entity.domain.DomainResourceRef;
import top.hcode.hoj.pojo.entity.problem.Problem;
import top.hcode.hoj.pojo.entity.training.Training;
import top.hcode.hoj.pojo.entity.user.UserInfo;

import javax.annotation.Resource;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/domain")
public class DomainController {

    private static final Pattern VALID_ID = Pattern.compile("^[a-z0-9_-]{2,32}$");
    private static final Set<String> VALID_ROLES = new HashSet<>(Arrays.asList("root", "admin", "problem_admin", "course_admin", "default_user"));

    @Resource private DomainMapper domainMapper;
    @Resource private DomainMemberMapper domainMemberMapper;
    @Resource private DomainResourceRefMapper domainResourceRefMapper;
    @Resource private DomainPermissionService domainPermissionService;
    @Resource private UserInfoEntityService userInfoEntityService;
    @Resource private ProblemEntityService problemEntityService;
    @Resource private TrainingEntityService trainingEntityService;

    @GetMapping("/list")
    @AnonApi
    public CommonResult<List<JSONObject>> list(@RequestParam(required = false) String keyword) {
        String uid = domainPermissionService.currentUid();
        QueryWrapper<Domain> qw = new QueryWrapper<Domain>().eq("status", true);
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            qw.and(w -> w.like("id", kw).or().like("name", kw));
        }
        qw.orderByAsc("id");
        List<Domain> domains = domainMapper.selectList(qw);

        Map<String, String> myRoles = new HashMap<>();
        if (uid != null) {
            for (DomainMember m : domainMemberMapper.selectList(new QueryWrapper<DomainMember>().eq("uid", uid))) {
                myRoles.put(m.getDomainId(), m.getRole());
            }
        }

        List<JSONObject> out = new ArrayList<>();
        for (Domain d : domains) {
            boolean isDefault = DomainContext.DEFAULT_DOMAIN.equals(d.getId());
            String role = domainPermissionService.isGlobalRoot()
                    ? DomainPermissionService.ROLE_OWNER
                    : myRoles.getOrDefault(d.getId(), isDefault ? DomainPermissionService.ROLE_MEMBER : null);
            int memberCount = domainMemberMapper.selectCount(new QueryWrapper<DomainMember>().eq("domain_id", d.getId()));
            int problemCount = problemEntityService.count(new QueryWrapper<Problem>().eq("domain_id", d.getId()));
            int refProbCount = domainResourceRefMapper.selectCount(
                    new QueryWrapper<DomainResourceRef>().eq("domain_id", d.getId()).eq("resource_type", DomainPermissionService.REF_PROBLEM));
            out.add(new JSONObject()
                    .set("id", d.getId())
                    .set("name", d.getName())
                    .set("bulletin", d.getBulletin())
                    .set("avatar", d.getAvatar())
                    .set("joinMode", d.getJoinMode())
                    .set("joined", isDefault || role != null)
                    .set("role", role)
                    .set("canManage", domainPermissionService.canManageDomain(d.getId()))
                    .set("memberCount", memberCount)
                    .set("problemCount", problemCount + refProbCount));
        }
        return CommonResult.successResponse(out);
    }

    @GetMapping("/current")
    @AnonApi
    public CommonResult<JSONObject> current() {
        String domainId = DomainContext.getDomainId();
        Domain d = domainPermissionService.getDomainOrDefault(domainId);
        String uid = domainPermissionService.currentUid();
        String role = domainPermissionService.getRole(d.getId(), uid);
        int memberCount = domainMemberMapper.selectCount(new QueryWrapper<DomainMember>().eq("domain_id", d.getId()));
        JSONObject res = new JSONObject()
                .set("id", d.getId())
                .set("name", d.getName())
                .set("bulletin", d.getBulletin())
                .set("avatar", d.getAvatar())
                .set("joinMode", d.getJoinMode())
                .set("role", role)
                .set("canManage", domainPermissionService.canManageDomain(d.getId()))
                .set("canManageProblems", domainPermissionService.canManageProblems(d.getId()))
                .set("memberCount", memberCount);
        if (domainPermissionService.canManageDomain(d.getId())) {
            res.set("inviteCode", d.getInviteCode());
        }
        return CommonResult.successResponse(res);
    }

    @PostMapping("/join")
    @RequiresAuthentication
    public CommonResult<Void> join(@RequestBody Map<String, Object> body) {
        String domainId = body.get("domainId") == null ? "" : String.valueOf(body.get("domainId")).trim();
        String inviteCode = body.get("inviteCode") == null ? "" : String.valueOf(body.get("inviteCode")).trim();
        Domain d = domainMapper.selectById(domainId);
        if (d == null || !Boolean.TRUE.equals(d.getStatus())) {
            return CommonResult.errorResponse("域不存在或已禁用");
        }
        String uid = domainPermissionService.currentUid();
        if (domainMemberMapper.selectCount(new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", uid)) > 0) {
            return CommonResult.successResponse("已在当前域中");
        }
        if ("CLOSED".equalsIgnoreCase(d.getJoinMode()) && !domainPermissionService.isGlobalRoot()) {
            return CommonResult.errorResponse("该域禁止自主加入，请联系域管理员添加", ResultStatus.FORBIDDEN);
        }
        if ("INVITE".equalsIgnoreCase(d.getJoinMode()) && !domainPermissionService.isGlobalRoot()) {
            if (d.getInviteCode() == null || !d.getInviteCode().equals(inviteCode)) {
                return CommonResult.errorResponse("邀请码错误", ResultStatus.FORBIDDEN);
            }
        }
        domainMemberMapper.insert(new DomainMember()
                .setDomainId(domainId)
                .setUid(uid)
                .setRole(DomainPermissionService.ROLE_MEMBER));
        return CommonResult.successResponse("加入成功");
    }

    @PostMapping("/leave")
    @RequiresAuthentication
    public CommonResult<Void> leave(@RequestBody Map<String, Object> body) {
        String domainId = body.get("domainId") == null ? "" : String.valueOf(body.get("domainId")).trim();
        if (DomainContext.DEFAULT_DOMAIN.equals(domainId)) {
            return CommonResult.errorResponse("不能退出默认域");
        }
        String uid = domainPermissionService.currentUid();
        domainMemberMapper.delete(new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", uid));
        return CommonResult.successResponse("已退出该域");
    }

    @PostMapping("/create")
    @RequiresAuthentication
    public CommonResult<Domain> create(@RequestBody Map<String, Object> body) {
        if (!domainPermissionService.isGlobalRoot()) {
            return CommonResult.errorResponse("仅默认域超级管理员可创建新域", ResultStatus.FORBIDDEN);
        }
        String id = body.get("id") == null ? "" : String.valueOf(body.get("id")).trim().toLowerCase();
        String name = body.get("name") == null ? "" : String.valueOf(body.get("name")).trim();
        if (!VALID_ID.matcher(id).matches()) {
            return CommonResult.errorResponse("域 ID 只能包含小写字母、数字、下划线或横杠，长度 2~32");
        }
        if (name.isEmpty()) {
            return CommonResult.errorResponse("域名称不能为空");
        }
        if (domainMapper.selectById(id) != null) {
            return CommonResult.errorResponse("该域 ID 已存在");
        }
        String uid = domainPermissionService.currentUid();
        Domain d = new Domain()
                .setId(id)
                .setName(name)
                .setBulletin(body.get("bulletin") == null ? "" : String.valueOf(body.get("bulletin")))
                .setAvatar(body.get("avatar") == null ? "" : String.valueOf(body.get("avatar")))
                .setOwnerUid(uid)
                .setJoinMode(body.get("joinMode") == null ? "PUBLIC" : String.valueOf(body.get("joinMode")))
                .setInviteCode(body.get("inviteCode") == null ? "" : String.valueOf(body.get("inviteCode")))
                .setStatus(true);
        domainMapper.insert(d);
        domainMemberMapper.insert(new DomainMember()
                .setDomainId(id).setUid(uid).setRole(DomainPermissionService.ROLE_OWNER));
        return CommonResult.successResponse(d);
    }

    @PutMapping("/settings")
    @RequiresAuthentication
    public CommonResult<Domain> updateSettings(@RequestBody Map<String, Object> body) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageDomain(domainId)) {
            return CommonResult.errorResponse("无权修改当前域设置", ResultStatus.FORBIDDEN);
        }
        Domain d = domainMapper.selectById(domainId);
        if (d == null) return CommonResult.errorResponse("域不存在");
        if (body.containsKey("name") && body.get("name") != null) d.setName(String.valueOf(body.get("name")).trim());
        if (body.containsKey("bulletin")) d.setBulletin(body.get("bulletin") == null ? "" : String.valueOf(body.get("bulletin")));
        if (body.containsKey("avatar")) d.setAvatar(body.get("avatar") == null ? "" : String.valueOf(body.get("avatar")));
        if (body.containsKey("joinMode") && body.get("joinMode") != null) d.setJoinMode(String.valueOf(body.get("joinMode")));
        if (body.containsKey("inviteCode")) d.setInviteCode(body.get("inviteCode") == null ? "" : String.valueOf(body.get("inviteCode")).trim());
        domainMapper.updateById(d);
        return CommonResult.successResponse(d);
    }

    @GetMapping("/members")
    @RequiresAuthentication
    public CommonResult<List<JSONObject>> members() {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageDomain(domainId)) {
            return CommonResult.errorResponse("无权查看域成员", ResultStatus.FORBIDDEN);
        }
        List<DomainMember> list = domainMemberMapper.selectList(
                new QueryWrapper<DomainMember>().eq("domain_id", domainId).orderByAsc("id"));
        Set<String> uids = list.stream().map(DomainMember::getUid).collect(Collectors.toSet());
        Map<String, UserInfo> uMap = new HashMap<>();
        if (!uids.isEmpty()) {
            for (UserInfo u : userInfoEntityService.list(new QueryWrapper<UserInfo>().in("uuid", uids))) {
                uMap.put(u.getUuid(), u);
            }
        }
        List<JSONObject> out = new ArrayList<>();
        for (DomainMember m : list) {
            UserInfo u = uMap.get(m.getUid());
            out.add(new JSONObject()
                    .set("id", m.getId())
                    .set("uid", m.getUid())
                    .set("username", u == null ? m.getUid() : u.getUsername())
                    .set("realname", u == null ? "" : (u.getRealname() == null ? "" : u.getRealname()))
                    .set("nickname", u == null ? "" : (u.getNickname() == null ? "" : u.getNickname()))
                    .set("role", m.getRole())
                    .set("gmtCreate", m.getGmtCreate()));
        }
        return CommonResult.successResponse(out);
    }

    @PostMapping("/member")
    @RequiresAuthentication
    public CommonResult<Void> addMember(@RequestBody Map<String, Object> body) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageDomain(domainId)) {
            return CommonResult.errorResponse("无权管理域成员", ResultStatus.FORBIDDEN);
        }
        String username = body.get("username") == null ? "" : String.valueOf(body.get("username")).trim();
        String role = body.get("role") == null ? DomainPermissionService.ROLE_MEMBER : String.valueOf(body.get("role")).trim();
        if (!VALID_ROLES.contains(role)) role = DomainPermissionService.ROLE_MEMBER;
        UserInfo u = userInfoEntityService.getOne(new QueryWrapper<UserInfo>().eq("username", username), false);
        if (u == null) return CommonResult.errorResponse("用户不存在: " + username);

        DomainMember exist = domainMemberMapper.selectOne(
                new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", u.getUuid()).last("limit 1"));
        if (exist != null) {
            exist.setRole(role);
            domainMemberMapper.updateById(exist);
        } else {
            domainMemberMapper.insert(new DomainMember().setDomainId(domainId).setUid(u.getUuid()).setRole(role));
        }
        return CommonResult.successResponse("操作成功");
    }

    @PutMapping("/member/role")
    @RequiresAuthentication
    public CommonResult<Void> updateRole(@RequestBody Map<String, Object> body) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageDomain(domainId)) {
            return CommonResult.errorResponse("无权修改成员角色", ResultStatus.FORBIDDEN);
        }
        String uid = body.get("uid") == null ? "" : String.valueOf(body.get("uid"));
        String role = body.get("role") == null ? DomainPermissionService.ROLE_MEMBER : String.valueOf(body.get("role"));
        if (!VALID_ROLES.contains(role)) return CommonResult.errorResponse("无效角色");
        DomainMember m = domainMemberMapper.selectOne(
                new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", uid).last("limit 1"));
        if (m == null) return CommonResult.errorResponse("成员不存在");
        m.setRole(role);
        domainMemberMapper.updateById(m);
        return CommonResult.successResponse("已更新角色");
    }

    @DeleteMapping("/member")
    @RequiresAuthentication
    public CommonResult<Void> removeMember(@RequestParam String uid) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageDomain(domainId)) {
            return CommonResult.errorResponse("无权移除成员", ResultStatus.FORBIDDEN);
        }
        domainMemberMapper.delete(new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", uid));
        return CommonResult.successResponse("已移除");
    }

    /** 列出当前子域已引用的默认域题目/题单，以及可引用的默认域资源候选 */
    @GetMapping("/refs")
    @RequiresAuthentication
    public CommonResult<JSONObject> listRefs(
            @RequestParam(defaultValue = "PROBLEM") String type,
            @RequestParam(required = false) String keyword) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageProblems(domainId)) {
            return CommonResult.errorResponse("无权管理域资源引用", ResultStatus.FORBIDDEN);
        }
        if (DomainContext.DEFAULT_DOMAIN.equals(domainId)) {
            return CommonResult.successResponse(new JSONObject().set("refs", Collections.emptyList()).set("candidates", Collections.emptyList()));
        }
        List<DomainResourceRef> refs = domainResourceRefMapper.selectList(
                new QueryWrapper<DomainResourceRef>().eq("domain_id", domainId).eq("resource_type", type).orderByDesc("id"));
        Set<Long> refIds = refs.stream().map(DomainResourceRef::getResourceId).collect(Collectors.toSet());

        List<JSONObject> refItems = new ArrayList<>();
        List<JSONObject> candidates = new ArrayList<>();
        String kw = keyword == null ? "" : keyword.trim();

        if (DomainPermissionService.REF_PROBLEM.equalsIgnoreCase(type)) {
            if (!refIds.isEmpty()) {
                for (Problem p : problemEntityService.list(new QueryWrapper<Problem>().in("id", refIds))) {
                    refItems.add(new JSONObject().set("id", p.getId()).set("problemId", p.getProblemId()).set("title", p.getTitle()));
                }
            }
            QueryWrapper<Problem> pqw = new QueryWrapper<Problem>().eq("domain_id", DomainContext.DEFAULT_DOMAIN);
            if (!kw.isEmpty()) pqw.and(w -> w.like("title", kw).or().like("problem_id", kw));
            pqw.orderByDesc("id").last("limit 50");
            for (Problem p : problemEntityService.list(pqw)) {
                candidates.add(new JSONObject()
                        .set("id", p.getId()).set("problemId", p.getProblemId()).set("title", p.getTitle())
                        .set("referenced", refIds.contains(p.getId())));
            }
        } else {
            if (!refIds.isEmpty()) {
                for (Training t : trainingEntityService.list(new QueryWrapper<Training>().in("id", refIds))) {
                    refItems.add(new JSONObject().set("id", t.getId()).set("title", t.getTitle()));
                }
            }
            QueryWrapper<Training> tqw = new QueryWrapper<Training>().eq("domain_id", DomainContext.DEFAULT_DOMAIN);
            if (!kw.isEmpty()) tqw.like("title", kw);
            tqw.orderByDesc("id").last("limit 50");
            for (Training t : trainingEntityService.list(tqw)) {
                candidates.add(new JSONObject()
                        .set("id", t.getId()).set("title", t.getTitle())
                        .set("referenced", refIds.contains(t.getId())));
            }
        }
        return CommonResult.successResponse(new JSONObject().set("refs", refItems).set("candidates", candidates));
    }

    @PostMapping("/ref")
    @RequiresAuthentication
    public CommonResult<Void> addRef(@RequestBody Map<String, Object> body) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageProblems(domainId)) {
            return CommonResult.errorResponse("无权引用资源", ResultStatus.FORBIDDEN);
        }
        if (DomainContext.DEFAULT_DOMAIN.equals(domainId)) {
            return CommonResult.errorResponse("默认域无需引用自身资源");
        }
        String type = String.valueOf(body.getOrDefault("type", DomainPermissionService.REF_PROBLEM)).toUpperCase();
        Long resourceId = Long.valueOf(String.valueOf(body.get("resourceId")));
        if (domainResourceRefMapper.selectCount(new QueryWrapper<DomainResourceRef>()
                .eq("domain_id", domainId).eq("resource_type", type).eq("resource_id", resourceId)) == 0) {
            domainResourceRefMapper.insert(new DomainResourceRef()
                    .setDomainId(domainId)
                    .setResourceType(type)
                    .setResourceId(resourceId)
                    .setAddedBy(domainPermissionService.currentUid()));
        }
        return CommonResult.successResponse("已引用到当前域");
    }

    @DeleteMapping("/ref")
    @RequiresAuthentication
    public CommonResult<Void> removeRef(@RequestParam String type, @RequestParam Long resourceId) {
        String domainId = DomainContext.getDomainId();
        if (!domainPermissionService.canManageProblems(domainId)) {
            return CommonResult.errorResponse("无权取消引用", ResultStatus.FORBIDDEN);
        }
        domainResourceRefMapper.delete(new QueryWrapper<DomainResourceRef>()
                .eq("domain_id", domainId).eq("resource_type", type.toUpperCase()).eq("resource_id", resourceId));
        return CommonResult.successResponse("已取消引用");
    }
}
