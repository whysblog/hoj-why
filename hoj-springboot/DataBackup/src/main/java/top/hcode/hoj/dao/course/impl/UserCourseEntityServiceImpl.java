package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.UserCourseEntityService;
import top.hcode.hoj.mapper.UserCourseMapper;
import top.hcode.hoj.pojo.entity.course.UserCourse;

@Service
public class UserCourseEntityServiceImpl extends ServiceImpl<UserCourseMapper, UserCourse> implements UserCourseEntityService {
}
