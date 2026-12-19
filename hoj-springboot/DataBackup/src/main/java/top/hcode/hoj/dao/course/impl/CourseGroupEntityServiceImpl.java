package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseGroupEntityService;
import top.hcode.hoj.mapper.CourseGroupMapper;
import top.hcode.hoj.pojo.entity.course.CourseGroup;

@Service
public class CourseGroupEntityServiceImpl
        extends ServiceImpl<CourseGroupMapper, CourseGroup>
        implements CourseGroupEntityService {
}
