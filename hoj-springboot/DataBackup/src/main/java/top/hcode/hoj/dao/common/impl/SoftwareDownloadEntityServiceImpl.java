package top.hcode.hoj.dao.common.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.common.SoftwareDownloadEntityService;
import top.hcode.hoj.mapper.SoftwareDownloadMapper;
import top.hcode.hoj.pojo.entity.common.SoftwareDownload;

@Service
public class SoftwareDownloadEntityServiceImpl
        extends ServiceImpl<SoftwareDownloadMapper, SoftwareDownload>
        implements SoftwareDownloadEntityService {
}
