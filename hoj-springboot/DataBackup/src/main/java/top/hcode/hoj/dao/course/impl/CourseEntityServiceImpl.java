package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseEntityService;
import top.hcode.hoj.mapper.CourseMapper;
import top.hcode.hoj.pojo.entity.course.Course;

@Service
public class CourseEntityServiceImpl extends ServiceImpl<CourseMapper, Course> implements CourseEntityService {
}
