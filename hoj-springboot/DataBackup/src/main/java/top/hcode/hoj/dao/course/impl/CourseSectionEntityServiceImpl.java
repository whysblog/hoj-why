package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseSectionEntityService;
import top.hcode.hoj.mapper.CourseSectionMapper;
import top.hcode.hoj.pojo.entity.course.CourseSection;

@Service
public class CourseSectionEntityServiceImpl extends ServiceImpl<CourseSectionMapper, CourseSection> implements CourseSectionEntityService {
}
