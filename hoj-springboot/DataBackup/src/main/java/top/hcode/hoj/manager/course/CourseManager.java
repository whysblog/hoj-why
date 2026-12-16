package top.hcode.hoj.manager.course;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.springframework.stereotype.Component;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.exception.StatusForbiddenException;
import top.hcode.hoj.dao.course.*;
import top.hcode.hoj.mapper.CourseManagerGrantMapper;
import top.hcode.hoj.dao.training.TrainingProblemEntityService;
import top.hcode.hoj.pojo.entity.course.*;
import top.hcode.hoj.pojo.vo.ProblemVO;
import top.hcode.hoj.shiro.AccountProfile;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 课程(用户侧):权限 = 管理员角色 或 user_course 中有未过期记录。
 * 课时题单直接复用现有 training / training_problem 数据。
 */
@Component
public class CourseManager {

    @Resource private CourseEntityService courseService;
    @Resource private CourseManagerGrantMapper managerGrantMapper;
    @Resource private CourseSectionEntityService sectionService;
    @Resource private CourseLessonEntityService lessonService;
    @Resource private UserCourseEntityService userCourseService;
    @Resource private CourseLessonProgressEntityService progressService;
    @Resource private TrainingProblemEntityService trainingProblemEntityService;

    private AccountProfile me() {
        return (AccountProfile) SecurityUtils.getSubject().getPrincipal();
    }

    static final String NOT_REQUIRED = "NOT_REQUIRED";
    static final String PENDING = "PENDING";
    static final String APPROVED = "APPROVED";
    static final String REJECTED = "REJECTED";

    static String currentUid() {
        AccountProfile p = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        return p == null ? null : p.getUid();
    }

    static boolean isCourseOwner(Course c) {
        String uid = currentUid();
        return c != null && uid != null && uid.equals(c.getOwnerUid())
                && SecurityUtils.getSubject().hasRole("course_admin");
    }

    boolean canManage(Course c) {
        if (c == null) return false;
        if (isGeneralAdmin() || isCourseOwner(c)) return true;
        String uid = currentUid();
        return uid != null && SecurityUtils.getSubject().hasRole("course_admin")
                && managerGrantMapper.selectCount(new QueryWrapper<CourseManagerGrant>()
                    .eq("cid", c.getId()).eq("uid", uid)) > 0;
    }

    static boolean isPublished(Course c) {
        return c != null && Boolean.TRUE.equals(c.getStatus())
                && (NOT_REQUIRED.equals(c.getReviewStatus()) || APPROVED.equals(c.getReviewStatus()));
    }

    private JSONObject publicCourse(Course c) {
        JSONObject result = new JSONObject(c);
        result.remove("ownerUid");
        result.remove("reviewStatus");
        result.remove("reviewVersion");
        return result;
    }

    static boolean isGeneralAdmin() {
        return SecurityUtils.getSubject().hasRole("root")
                || SecurityUtils.getSubject().hasRole("admin")
                || SecurityUtils.getSubject().hasRole("problem_admin");
    }

    /** 是否拥有课程学习权限 */
    public boolean hasAccess(Long cid, String uid) {
        return hasAccess(courseService.getById(cid), uid);
    }

    private boolean hasAccess(Course c, String uid) {
        if (c == null || uid == null) return false;
        if (canManage(c)) return true;
        if (!isPublished(c)) return false;
        Long cid = c.getId();
        QueryWrapper<UserCourse> qw = new QueryWrapper<>();
        qw.eq("cid", cid).eq("uid", uid)
          .and(w -> w.isNull("expire_time").or().gt("expire_time", new Date()));
        return userCourseService.count(qw) > 0;
    }

    private Course requireOnline(Long cid) throws StatusFailException {
        Course c = courseService.getById(cid);
        if (c == null || (!isPublished(c) && !canManage(c))) {
            throw new StatusFailException("课程不存在或已下架");
        }
        return c;
    }

    public List<JSONObject> getCourseList(String keyword, String level) {
        QueryWrapper<Course> qw = new QueryWrapper<>();
        qw.eq("status", true).in("review_status", NOT_REQUIRED, APPROVED).like(keyword != null && !keyword.isEmpty(), "title", keyword)
          .eq(level != null && !level.isEmpty() && !"全部".equals(level), "level", level)
          .orderByAsc("`rank`").orderByDesc("id");
        List<Course> list = courseService.list(qw);
        List<JSONObject> out = new ArrayList<>();
        for (Course c : list) {
            JSONObject o = publicCourse(c);
            o.set("lessons", lessonService.count(new QueryWrapper<CourseLesson>().eq("cid", c.getId())));
            o.set("learners", userCourseService.count(new QueryWrapper<UserCourse>().eq("cid", c.getId())));
            out.add(o);
        }
        return out;
    }

    public JSONObject getCourseDetail(Long cid) throws StatusFailException {
        Course c = requireOnline(cid);
        AccountProfile p = me();
        boolean access = p != null && hasAccess(c, p.getUid());
        Set<Long> done = p == null ? Collections.emptySet() : progressService.list(
                new QueryWrapper<CourseLessonProgress>().eq("cid", cid).eq("uid", p.getUid()))
                .stream().map(CourseLessonProgress::getLid).collect(Collectors.toSet());
        List<CourseSection> sections = sectionService.list(new QueryWrapper<CourseSection>().eq("cid", cid).orderByAsc("`rank`", "id"));
        List<CourseLesson> lessons = lessonService.list(new QueryWrapper<CourseLesson>().eq("cid", cid).orderByAsc("`rank`", "id"));
        List<JSONObject> secs = new ArrayList<>();
        for (CourseSection s : sections) {
            JSONObject so = new JSONObject(s);
            List<JSONObject> ls = new ArrayList<>();
            for (CourseLesson l : lessons) {
                if (!s.getId().equals(l.getSid())) continue;
                JSONObject lo = new JSONObject();
                lo.set("id", l.getId()).set("title", l.getTitle()).set("freePreview", l.getFreePreview())
                  .set("done", done.contains(l.getId()))
                  .set("locked", !access && !Boolean.TRUE.equals(l.getFreePreview()));
                ls.add(lo);
            }
            so.set("lessons", ls);
            secs.add(so);
        }
        JSONObject res = publicCourse(c);
        res.set("hasAccess", access).set("sections", secs)
           .set("totalLessons", lessons.size()).set("doneLessons", done.size());
        return res;
    }

    /** 免费课程自助加入;其余课程必须由管理员分配或购买 */
    public void enroll(Long cid) throws StatusFailException, StatusForbiddenException {
        Course c = requireOnline(cid);
        AccountProfile p = me();
        if (!"FREE".equals(c.getAccessType()) || (c.getPrice() != null && c.getPrice() > 0)) {
            throw new StatusForbiddenException("该课程需由管理员分配或购买后才能学习");
        }
        if (hasAccess(c, p.getUid())) return;
        userCourseService.remove(new QueryWrapper<UserCourse>().eq("cid", cid).eq("uid", p.getUid()));
        userCourseService.save(new UserCourse().setCid(cid).setUid(p.getUid()).setSource("FREE"));
    }

    public List<JSONObject> getMyCourses() {
        AccountProfile p = me();
        List<UserCourse> ucs = userCourseService.list(new QueryWrapper<UserCourse>().eq("uid", p.getUid())
                .and(w -> w.isNull("expire_time").or().gt("expire_time", new Date())));
        List<JSONObject> out = new ArrayList<>();
        for (UserCourse uc : ucs) {
            Course c = courseService.getById(uc.getCid());
            if (!isPublished(c)) continue;
            int total = (int) lessonService.count(new QueryWrapper<CourseLesson>().eq("cid", c.getId()));
            int done = (int) progressService.count(new QueryWrapper<CourseLessonProgress>().eq("cid", c.getId()).eq("uid", p.getUid()));
            out.add(publicCourse(c).set("source", uc.getSource()).set("expireTime", uc.getExpireTime())
                    .set("totalLessons", total).set("doneLessons", done));
        }
        return out;
    }

    private CourseLesson requireLesson(Long lid) throws StatusFailException, StatusForbiddenException {
        CourseLesson l = lessonService.getById(lid);
        if (l == null) throw new StatusFailException("课时不存在");
        Course c = requireOnline(l.getCid());
        if (!Boolean.TRUE.equals(l.getFreePreview()) && !hasAccess(c, me().getUid())) {
            throw new StatusForbiddenException("您没有该课程的学习权限");
        }
        return l;
    }

    public CourseLesson getLesson(Long lid) throws StatusFailException, StatusForbiddenException {
        CourseLesson l = requireLesson(lid);
        String u = l.getVideoUrl();
        if (u != null && (u.startsWith("/api/course/video/") || u.startsWith("/api/public/file/"))) {
            String fn = u.substring(u.lastIndexOf('/') + 1);
            int dot = fn.lastIndexOf('.');
            if (dot > 0) {
                String id = fn.substring(0, dot);
                java.io.File m3u8 = new java.io.File(top.hcode.hoj.utils.Constants.File.COURSE_FILE_FOLDER.getPath() + "/hls/" + id, "index.m3u8");
                if (m3u8.exists()) {
                    l.setVideoUrl("/api/course/hls/" + id + "/index.m3u8");
                }
            }
        }
        return l;
    }

    /** 课时关联的题单题目:课程权限即可访问,无需再输入题单密码 */
    public List<ProblemVO> getLessonProblems(Long lid) throws StatusFailException, StatusForbiddenException {
        CourseLesson l = requireLesson(lid);
        if (l.getTid() == null) return new ArrayList<>();
        return trainingProblemEntityService.getTrainingProblemList(l.getTid());
    }

    public void finishLesson(Long lid) throws StatusFailException, StatusForbiddenException {
        CourseLesson l = requireLesson(lid);
        String uid = me().getUid();
        if (progressService.count(new QueryWrapper<CourseLessonProgress>().eq("lid", lid).eq("uid", uid)) == 0) {
            progressService.save(new CourseLessonProgress().setCid(l.getCid()).setLid(lid).setUid(uid));
        }
    }
}