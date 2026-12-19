package top.hcode.hoj.dao.course.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.course.CourseRedeemCodeEntityService;
import top.hcode.hoj.mapper.CourseRedeemCodeMapper;
import top.hcode.hoj.pojo.entity.course.CourseRedeemCode;

@Service
public class CourseRedeemCodeEntityServiceImpl
        extends ServiceImpl<CourseRedeemCodeMapper, CourseRedeemCode>
        implements CourseRedeemCodeEntityService {
}
