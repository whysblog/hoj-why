package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseLessonEntityService;
import top.hcode.hoj.mapper.CourseLessonMapper;
import top.hcode.hoj.pojo.entity.course.CourseLesson;

@Service
public class CourseLessonEntityServiceImpl extends ServiceImpl<CourseLessonMapper, CourseLesson> implements CourseLessonEntityService {
}
