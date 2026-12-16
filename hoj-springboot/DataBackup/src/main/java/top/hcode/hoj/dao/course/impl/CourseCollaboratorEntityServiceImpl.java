package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseCollaboratorEntityService;
import top.hcode.hoj.mapper.CourseCollaboratorMapper;
import top.hcode.hoj.pojo.entity.course.CourseCollaborator;

@Service
public class CourseCollaboratorEntityServiceImpl
        extends ServiceImpl<CourseCollaboratorMapper, CourseCollaborator>
        implements CourseCollaboratorEntityService {
}
