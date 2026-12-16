package top.hcode.hoj.manager.course;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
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
    @Resource private UserInfoEntityService userInfoEntityService;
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

    public List<Course> list() {
        return courseService.list(new QueryWrapper<Course>().orderByAsc("`rank`").orderByDesc("id"));
    }

    public Course save(Course c) throws StatusFailException {
        if (c.getTitle() == null || c.getTitle().trim().isEmpty()) throw new StatusFailException("课程标题不能为空");
        if (c.getPrice() == null) c.setPrice(0);
        if (c.getAccessType() == null) c.setAccessType("FREE");
        if (!"FREE".equals(c.getAccessType()) && !"ASSIGN".equals(c.getAccessType())) {
            throw new StatusFailException("accessType 只能是 FREE 或 ASSIGN");
        }
        if (c.getStatus() == null) c.setStatus(false);
        if (!courseService.saveOrUpdate(c)) throw new StatusFailException("保存失败");
        return c;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long cid) {
        courseService.removeById(cid);
        sectionService.remove(new QueryWrapper<CourseSection>().eq("cid", cid));
        lessonService.remove(new QueryWrapper<CourseLesson>().eq("cid", cid));
        userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid));
        progressService.remove(new QueryWrapper<CourseLessonProgress>().eq("cid", cid));
    }

    /** 获取完整大纲(含课时全部字段),供管理端编辑 */
    public JSONObject getOutline(Long cid) {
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
        if (courseService.getById(cid) == null) throw new StatusFailException("课程不存在");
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
                CourseLesson les = new CourseLesson().setCid(cid).setSid(sec.getId()).setRank(lr++)
                        .setTitle(String.valueOf(l.getOrDefault("title", "")))
                        .setVideoUrl((String) l.get("videoUrl")).setContent((String) l.get("content"))
                        .setResources((String) l.get("resources"))
                        .setFreePreview(Boolean.TRUE.equals(l.get("freePreview")))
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
    }

    public List<JSONObject> members(Long cid) {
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
        if (courseService.getById(cid) == null) throw new StatusFailException("课程不存在");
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

    public void revoke(Long cid, String uid) {
        userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid).eq("uid", uid));
    }
}