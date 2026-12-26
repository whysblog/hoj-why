package top.hcode.hoj.manager.course;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authz.UnauthorizedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.dao.course.*;
import top.hcode.hoj.dao.training.TrainingEntityService;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.pojo.entity.training.Training;
import top.hcode.hoj.pojo.entity.course.*;
import top.hcode.hoj.pojo.entity.user.UserInfo;
import top.hcode.hoj.shiro.AccountProfile;

import javax.annotation.Resource;
import java.util.*;

/** 课程管理端:课程/大纲维护、给用户分配或回收课程 */
@Component
public class AdminCourseManager {

    @Resource private CourseEntityService courseService;
    @Resource private CourseSectionEntityService sectionService;
    @Resource private CourseLessonEntityService lessonService;
    @Resource private UserCourseEntityService userCourseService;
    @Resource private CourseLessonProgressEntityService progressService;
    @Resource private CourseCollaboratorEntityService collaboratorService;
    @Resource private CourseRedeemCodeEntityService redeemCodeService;
    @Resource private CourseGroupEntityService courseGroupService;
    @Resource private top.hcode.hoj.dao.group.GroupEntityService groupEntityService;
    @Resource private UserInfoEntityService userInfoEntityService;
    @Resource private top.hcode.hoj.dao.user.UserRoleEntityService userRoleEntityService;
    @Resource private TrainingEntityService trainingEntityService;

    /**
     * 为课时新建一个题单。创建为 Private(随机密码) 题单:不会向普通用户开放自助注册,
     * 只能通过课程权限访问;题目仍在原有"题单管理 → 题目列表"里维护。
     */
    public Training createTraining(String title, String description) throws StatusFailException {
        if (!CourseManager.isGeneralAdmin()) throw new StatusFailException("请联系题单管理员新建题单");
        if (title == null || title.trim().isEmpty()) throw new StatusFailException("题单标题不能为空");
        AccountProfile op = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        Training t = new Training().setTitle(title.trim()).setDescription(description)
                .setAuthor(op.getUsername()).setAuth("Private")
                .setPrivatePwd(UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                .setStatus(true).setRank(0).setIsGroup(false);
        if (!trainingEntityService.save(t)) throw new StatusFailException("新建题单失败");
        return t;
    }

    /** 供课时选择已有题单(仅返回非团队题单) */
    public List<Training> listTrainings(String keyword) {
        QueryWrapper<Training> qw = new QueryWrapper<Training>().eq("is_group", false)
                .eq(!CourseManager.isGeneralAdmin(), "auth", "Public")
                .eq(!CourseManager.isGeneralAdmin(), "status", true)
                .like(keyword != null && !keyword.isEmpty(), "title", keyword)
                .orderByDesc("id").last("limit 50");
        List<Training> list = trainingEntityService.list(qw);
        list.forEach(x -> x.setPrivatePwd(null));
        return list;
    }

    private String operatorUid() {
        String uid = CourseManager.currentUid();
        if (uid == null || (!CourseManager.isGeneralAdmin()
                && !SecurityUtils.getSubject().hasRole("course_admin"))) {
            throw new UnauthorizedException("无课程管理权限");
        }
        return uid;
    }

    private boolean isCollaborator(Long cid, String uid) {
        if (cid == null || uid == null || collaboratorService == null) return false;
        return collaboratorService.count(new QueryWrapper<CourseCollaborator>().eq("cid", cid).eq("uid", uid)) > 0;
    }

    private boolean canEditCourse(Course c, String uid) {
        return CourseManager.canManage(c)
                || (c != null && SecurityUtils.getSubject().hasRole("course_admin") && isCollaborator(c.getId(), uid));
    }

    public List<Course> list() {
        String uid = operatorUid();
        String domainId = top.hcode.hoj.common.domain.DomainContext.getDomainId();
        if (CourseManager.isGeneralAdmin()) {
            return courseService.list(new QueryWrapper<Course>().eq("domain_id", domainId).orderByAsc("`rank`").orderByDesc("id"));
        }
        Set<Long> sharedIds = new HashSet<>();
        if (collaboratorService != null) {
            for (CourseCollaborator cc : collaboratorService.list(new QueryWrapper<CourseCollaborator>().eq("uid", uid))) {
                if (cc.getCid() != null) sharedIds.add(cc.getCid());
            }
        }
        QueryWrapper<Course> qw = new QueryWrapper<Course>();
        qw.eq("domain_id", domainId);
        if (sharedIds.isEmpty()) {
            qw.eq("owner_uid", uid);
        } else {
            qw.and(w -> w.eq("owner_uid", uid).or().in("id", sharedIds));
        }
        return courseService.list(qw.orderByAsc("`rank`").orderByDesc("id"));
    }

    // 写操作持有课程行锁直到事务提交，避免审核与内容变更交错。
    private Course requireManaged(Long cid, boolean lock) {
        String uid = operatorUid();
        if (cid == null) throw new UnauthorizedException("无课程管理权限");
        Course c = lock
                ? courseService.getOne(new QueryWrapper<Course>().eq("id", cid).last("FOR UPDATE"))
                : courseService.getById(cid);
        if (!canEditCourse(c, uid)) throw new UnauthorizedException("无课程管理权限");
        return c;
    }

    // 仅课程所有者或超级/普通管理员可执行（删除课程、管理协作者）。
    private Course requireOwnerOrGeneralAdmin(Long cid, boolean lock) {
        operatorUid();
        if (cid == null) throw new UnauthorizedException("无课程管理权限");
        Course c = lock
                ? courseService.getOne(new QueryWrapper<Course>().eq("id", cid).last("FOR UPDATE"))
                : courseService.getById(cid);
        if (!CourseManager.canManage(c)) throw new UnauthorizedException("仅课程所有者或管理员可执行此操作");
        return c;
    }

    private void invalidateReview(Course c) {
        // 专职课程管理员的内容变更始终待审；已进入审核流程的课程也必须重新审核。
        if (!CourseManager.isGeneralAdmin() || !CourseManager.NOT_REQUIRED.equals(c.getReviewStatus())) {
            c.setReviewStatus(CourseManager.PENDING).setStatus(false);
        }
        c.setReviewVersion((c.getReviewVersion() == null ? 0L : c.getReviewVersion()) + 1L);
    }

    @Transactional(rollbackFor = Exception.class)
    public Course save(Course input) throws StatusFailException {
        String uid = operatorUid();
        boolean creating = input.getId() == null;
        Course c = creating
                ? new Course().setOwnerUid(uid).setDomainId(top.hcode.hoj.common.domain.DomainContext.getDomainId())
                    .setReviewStatus(CourseManager.NOT_REQUIRED)
                    .setReviewVersion(0L).setStatus(false)
                : requireManaged(input.getId(), true);
        // 只接受课程内容字段；客户端提交的 ownerUid、审核状态、版本、上架状态一律不信任。
        c.setTitle(input.getTitle()).setDescription(input.getDescription()).setCover(input.getCover())
                .setTeacher(input.getTeacher()).setLevel(input.getLevel())
                .setPrice(input.getPrice() == null ? 0 : input.getPrice())
                .setAccessType(input.getAccessType() == null ? "FREE" : input.getAccessType())
                .setRank(input.getRank() == null ? 0 : input.getRank());
        if (c.getTitle() == null || c.getTitle().trim().isEmpty()) throw new StatusFailException("课程标题不能为空");
        if (!"FREE".equals(c.getAccessType()) && !"ASSIGN".equals(c.getAccessType())) {
            throw new StatusFailException("accessType 只能是 FREE 或 ASSIGN");
        }
        invalidateReview(c);
        if (!courseService.saveOrUpdate(c)) throw new StatusFailException("保存失败");
        return c;
    }

    @Transactional(rollbackFor = Exception.class)
    public void setStatus(Long cid, boolean online) throws StatusFailException {
        Course c = requireManaged(cid, true);
        boolean approved = CourseManager.APPROVED.equals(c.getReviewStatus());
        boolean exempt = CourseManager.isGeneralAdmin() && CourseManager.NOT_REQUIRED.equals(c.getReviewStatus());
        if (online && !approved && !exempt) {
            throw new StatusFailException("课程须经超级管理员审核通过后才能上架");
        }
        c.setStatus(online);
        if (!courseService.updateById(c)) throw new StatusFailException("更新上架状态失败");
    }

    @Transactional(rollbackFor = Exception.class)
    public void review(Long cid, Long version, boolean approve) throws StatusFailException {
        if (!SecurityUtils.getSubject().hasRole("root")) throw new UnauthorizedException("仅超级管理员可审核课程");
        Course c = requireManaged(cid, true);
        if (!CourseManager.PENDING.equals(c.getReviewStatus()) || version == null
                || !version.equals(c.getReviewVersion())) {
            throw new StatusFailException("课程已变更或不在待审核状态，请刷新后重新查看");
        }
        c.setReviewStatus(approve ? CourseManager.APPROVED : CourseManager.REJECTED).setStatus(false);
        if (!courseService.updateById(c)) throw new StatusFailException("审核失败");
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long cid) {
        requireOwnerOrGeneralAdmin(cid, true);
        courseService.removeById(cid);
        sectionService.remove(new QueryWrapper<CourseSection>().eq("cid", cid));
        lessonService.remove(new QueryWrapper<CourseLesson>().eq("cid", cid));
        userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid));
        progressService.remove(new QueryWrapper<CourseLessonProgress>().eq("cid", cid));
        if (collaboratorService != null) {
            collaboratorService.remove(new QueryWrapper<CourseCollaborator>().eq("cid", cid));
        }
    }

    public List<JSONObject> collaborators(Long cid) {
        requireOwnerOrGeneralAdmin(cid, false);
        List<JSONObject> out = new ArrayList<>();
        if (collaboratorService == null) return out;
        for (CourseCollaborator cc : collaboratorService.list(new QueryWrapper<CourseCollaborator>().eq("cid", cid).orderByDesc("id"))) {
            UserInfo ui = userInfoEntityService.getById(cc.getUid());
            out.add(new JSONObject(cc).set("username", ui == null ? null : ui.getUsername())
                    .set("nickname", ui == null ? null : ui.getNickname()));
        }
        return out;
    }

    /** 分享课程给指定的视频课程管理员（仅授予修改/大纲/分配学员权限，无删除权限） */
    @Transactional(rollbackFor = Exception.class)
    public JSONObject share(Long cid, List<String> usernames) throws StatusFailException {
        Course c = requireOwnerOrGeneralAdmin(cid, false);
        if (usernames == null || usernames.isEmpty()) throw new StatusFailException("用户名列表不能为空");
        AccountProfile op = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        List<String> shared = new ArrayList<>(), notFound = new ArrayList<>(), notCourseAdmin = new ArrayList<>();
        for (String name : usernames) {
            if (name == null || name.trim().isEmpty()) continue;
            String trimmed = name.trim();
            UserInfo ui = userInfoEntityService.getOne(new QueryWrapper<UserInfo>().eq("username", trimmed), false);
            if (ui == null) { notFound.add(trimmed); continue; }
            if (ui.getUuid().equals(c.getOwnerUid())) continue;
            boolean isCourseAdmin = userRoleEntityService.getRolesByUid(ui.getUuid()).stream()
                    .anyMatch(r -> "course_admin".equals(r.getRole()));
            if (!isCourseAdmin) { notCourseAdmin.add(trimmed); continue; }
            if (collaboratorService.count(new QueryWrapper<CourseCollaborator>().eq("cid", cid).eq("uid", ui.getUuid())) == 0) {
                collaboratorService.save(new CourseCollaborator().setCid(cid).setUid(ui.getUuid())
                        .setGrantedBy(op == null ? null : op.getUsername()));
            }
            shared.add(trimmed);
        }
        return new JSONObject().set("shared", shared).set("notFound", notFound).set("notCourseAdmin", notCourseAdmin);
    }

    public void unshare(Long cid, String uid) {
        requireOwnerOrGeneralAdmin(cid, false);
        if (collaboratorService != null) {
            collaboratorService.remove(new QueryWrapper<CourseCollaborator>().eq("cid", cid).eq("uid", uid));
        }
    }

    public List<CourseRedeemCode> listRedeemCodes(Long cid) {
        requireManaged(cid, false);
        return redeemCodeService.list(new QueryWrapper<CourseRedeemCode>().eq("cid", cid).orderByDesc("id"));
    }

    /** 批量生成课程兑换码 */
    @Transactional(rollbackFor = Exception.class)
    public List<CourseRedeemCode> generateRedeemCodes(Long cid, Integer count, Integer maxUses, Integer expireDays, Date codeExpireTime) throws StatusFailException {
        requireManaged(cid, false);
        int n = (count == null || count < 1) ? 1 : Math.min(count, 200);
        int m = (maxUses == null || maxUses < 1) ? 1 : maxUses;
        AccountProfile op = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        List<CourseRedeemCode> created = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String code;
            int guard = 0;
            do {
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k < 12; k++) {
                    if (k > 0 && k % 4 == 0) sb.append('-');
                    sb.append(chars.charAt(rnd.nextInt(chars.length())));
                }
                code = sb.toString();
            } while (redeemCodeService.count(new QueryWrapper<CourseRedeemCode>().eq("code", code)) > 0 && ++guard < 10);
            CourseRedeemCode rc = new CourseRedeemCode()
                    .setCid(cid).setCode(code).setMaxUses(m).setUsedCount(0)
                    .setExpireDays(expireDays != null && expireDays > 0 ? expireDays : null)
                    .setCodeExpireTime(codeExpireTime).setStatus(true)
                    .setCreatedBy(op == null ? null : op.getUsername());
            redeemCodeService.save(rc);
            created.add(rc);
        }
        return created;
    }

    public void deleteRedeemCode(Long id) throws StatusFailException {
        CourseRedeemCode rc = redeemCodeService.getById(id);
        if (rc == null) throw new StatusFailException("兑换码不存在");
        requireManaged(rc.getCid(), false);
        redeemCodeService.removeById(id);
    }

    public List<top.hcode.hoj.pojo.entity.group.Group> searchGroups(String keyword) {
        operatorUid();
        return groupEntityService.list(new QueryWrapper<top.hcode.hoj.pojo.entity.group.Group>()
                .like(keyword != null && !keyword.isEmpty(), "name", keyword)
                .orderByDesc("id").last("limit 50"));
    }

    public List<JSONObject> listCourseGroups(Long cid) {
        requireManaged(cid, false);
        List<JSONObject> out = new ArrayList<>();
        for (CourseGroup cg : courseGroupService.list(new QueryWrapper<CourseGroup>().eq("cid", cid).orderByDesc("id"))) {
            top.hcode.hoj.pojo.entity.group.Group g = groupEntityService.getById(cg.getGid());
            out.add(new JSONObject(cg).set("groupName", g == null ? ("#" + cg.getGid()) : g.getName()));
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public void assignGroup(Long cid, Long gid, Date expireTime) throws StatusFailException {
        requireManaged(cid, false);
        if (gid == null || groupEntityService.getById(gid) == null) throw new StatusFailException("团队不存在");
        AccountProfile op = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        courseGroupService.remove(new QueryWrapper<CourseGroup>().eq("cid", cid).eq("gid", gid));
        courseGroupService.save(new CourseGroup().setCid(cid).setGid(gid)
                .setExpireTime(expireTime).setAssignedBy(op == null ? null : op.getUsername()));
    }

    public void revokeGroup(Long cid, Long gid) {
        requireManaged(cid, false);
        courseGroupService.remove(new QueryWrapper<CourseGroup>().eq("cid", cid).eq("gid", gid));
    }

    /** 获取完整大纲(含课时全部字段),供管理端编辑 */
    public JSONObject getOutline(Long cid) {
        requireManaged(cid, false);
        return new JSONObject()
                .set("sections", sectionService.list(new QueryWrapper<CourseSection>().eq("cid", cid).orderByAsc("`rank`", "id")))
                .set("lessons", lessonService.list(new QueryWrapper<CourseLesson>().eq("cid", cid).orderByAsc("`rank`", "id")));
    }

    /**
     * 整体保存大纲。已有章节/课时按 id 更新,不在提交列表中的会被删除,
     * 同时清理被删课时的学习进度。sections[].lessons[] 为嵌套结构。
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOutline(Long cid, List<Map<String, Object>> sections) throws StatusFailException {
        Course c = requireManaged(cid, true);
        Set<Long> keepSec = new HashSet<>(), keepLes = new HashSet<>();
        int sr = 0;
        for (Map<String, Object> s : sections) {
            CourseSection sec = new CourseSection().setCid(cid).setRank(sr++)
                    .setTitle(String.valueOf(s.getOrDefault("title", "")));
            if (s.get("id") != null) {
                sec.setId(Long.valueOf(String.valueOf(s.get("id"))));
                CourseSection previous = sectionService.getById(sec.getId());
                if (previous == null || !cid.equals(previous.getCid())) throw new StatusFailException("章节不属于该课程");
            }
            sectionService.saveOrUpdate(sec);
            keepSec.add(sec.getId());
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> ls = (List<Map<String, Object>>) s.getOrDefault("lessons", new ArrayList<>());
            int lr = 0;
            for (Map<String, Object> l : ls) {
                boolean isLive = Boolean.TRUE.equals(l.get("isLive"));
                Integer liveStatus = 0;
                if (l.get("liveStatus") != null && !"".equals(String.valueOf(l.get("liveStatus")))) {
                    try { liveStatus = Integer.valueOf(String.valueOf(l.get("liveStatus"))); } catch (Exception ignored) {}
                }
                Date liveStartTime = null;
                if (l.get("liveStartTime") != null && !"".equals(String.valueOf(l.get("liveStartTime")))) {
                    try {
                        String sTime = String.valueOf(l.get("liveStartTime")).trim();
                        liveStartTime = cn.hutool.core.date.DateUtil.parse(sTime);
                    } catch (Exception ignored) {}
                }
                String liveStreamKey = l.get("liveStreamKey") == null ? null : String.valueOf(l.get("liveStreamKey")).trim();
                if (isLive && (liveStreamKey == null || liveStreamKey.isEmpty())) {
                    liveStreamKey = "c" + cid + "_" + cn.hutool.core.util.RandomUtil.randomString("abcdefghjkmnpqrstuvwxyz23456789", 8);
                }
                String liveUrl = l.get("liveUrl") == null ? null : String.valueOf(l.get("liveUrl")).trim();

                CourseLesson les = new CourseLesson().setCid(cid).setSid(sec.getId()).setRank(lr++)
                        .setTitle(String.valueOf(l.getOrDefault("title", "")))
                        .setVideoUrl((String) l.get("videoUrl")).setContent((String) l.get("content"))
                        .setResources((String) l.get("resources"))
                        .setFreePreview(Boolean.TRUE.equals(l.get("freePreview")))
                        .setIsLive(isLive)
                        .setLiveStatus(liveStatus)
                        .setLiveStartTime(liveStartTime)
                        .setLiveStreamKey(liveStreamKey)
                        .setLiveUrl(liveUrl)
                        .setTid(l.get("tid") == null || "".equals(l.get("tid")) ? null : Long.valueOf(String.valueOf(l.get("tid"))));
                CourseLesson previous = null;
                if (l.get("id") != null) {
                    les.setId(Long.valueOf(String.valueOf(l.get("id"))));
                    previous = lessonService.getById(les.getId());
                    if (previous == null || !cid.equals(previous.getCid())) throw new StatusFailException("课时不属于该课程");
                }
                if (!CourseManager.isGeneralAdmin() && les.getTid() != null) {
                    // 已有课时的关联可保留；新关联必须为公开、启用的非团队题单。
                    if (previous == null || !cid.equals(previous.getCid())
                            || !Objects.equals(previous.getTid(), les.getTid())) {
                        Training t = trainingEntityService.getById(les.getTid());
                        if (t == null || !Boolean.FALSE.equals(t.getIsGroup())
                                || !Boolean.TRUE.equals(t.getStatus()) || !"Public".equals(t.getAuth())) {
                            throw new StatusFailException("只能新关联已公开的非团队题单");
                        }
                    }
                }
                lessonService.saveOrUpdate(les);
                keepLes.add(les.getId());
            }
        }
        sectionService.remove(new QueryWrapper<CourseSection>().eq("cid", cid).notIn(!keepSec.isEmpty(), "id", keepSec));
        QueryWrapper<CourseLesson> del = new QueryWrapper<CourseLesson>().eq("cid", cid).notIn(!keepLes.isEmpty(), "id", keepLes);
        List<Long> gone = new ArrayList<>();
        lessonService.list(del).forEach(x -> gone.add(x.getId()));
        lessonService.remove(del);
        if (!gone.isEmpty()) progressService.remove(new QueryWrapper<CourseLessonProgress>().in("lid", gone));
        invalidateReview(c);
        if (!courseService.updateById(c)) throw new StatusFailException("保存审核状态失败");
    }

    public List<JSONObject> members(Long cid) {
        requireManaged(cid, false);
        List<JSONObject> out = new ArrayList<>();
        for (UserCourse uc : userCourseService.list(new QueryWrapper<UserCourse>().eq("cid", cid).orderByDesc("id"))) {
            UserInfo ui = userInfoEntityService.getById(uc.getUid());
            out.add(new JSONObject(uc).set("username", ui == null ? null : ui.getUsername())
                    .set("nickname", ui == null ? null : ui.getNickname()));
        }
        return out;
    }

    /** 按用户名批量分配课程;expireTime 为空则永久有效;已有记录则更新有效期 */
    @Transactional(rollbackFor = Exception.class)
    public JSONObject assign(Long cid, List<String> usernames, Date expireTime) throws StatusFailException {
        requireManaged(cid, true);
        if (usernames == null || usernames.isEmpty()) throw new StatusFailException("用户名列表不能为空");
        AccountProfile op = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        List<String> ok = new ArrayList<>(), missing = new ArrayList<>();
        for (String name : usernames) {
            if (name == null || name.trim().isEmpty()) continue;
            UserInfo ui = userInfoEntityService.getOne(new QueryWrapper<UserInfo>().eq("username", name.trim()), false);
            if (ui == null) { missing.add(name.trim()); continue; }
            userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid).eq("uid", ui.getUuid()));
            userCourseService.save(new UserCourse().setCid(cid).setUid(ui.getUuid()).setSource("ADMIN")
                    .setExpireTime(expireTime).setAssignedBy(op.getUsername()));
            ok.add(name.trim());
        }
        return new JSONObject().set("assigned", ok).set("notFound", missing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long cid, String uid) {
        requireManaged(cid, true);
        userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid).eq("uid", uid));
    }
}