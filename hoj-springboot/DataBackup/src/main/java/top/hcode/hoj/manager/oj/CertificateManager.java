package top.hcode.hoj.manager.oj;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import top.hcode.hoj.pojo.entity.common.Certificate;
import top.hcode.hoj.service.oj.CertificateService;

import javax.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.URLEncoder;
import java.util.List;

/**
 * @Author: Manus
 * @Date: 2026/01/29
 * @Description: 证书业务逻辑层
 */
@Component
@Slf4j(topic = "hoj")
public class CertificateManager {

    @Autowired
    private CertificateService certificateService;

    public List<Certificate> getCertificates(String name, String idCard) {
        QueryWrapper<Certificate> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("name", name).eq("id_card", idCard)
                .eq("domain_id", top.hcode.hoj.common.domain.DomainContext.getDomainId());
        return certificateService.list(queryWrapper);
    }

    public Certificate getCertificateById(Long id) {
        return certificateService.getById(id);
    }

    public void saveCertificate(Certificate certificate) {
        certificate.setDomainId(top.hcode.hoj.common.domain.DomainContext.getDomainId());
        certificateService.save(certificate);
    }

    public void saveCertificates(List<Certificate> certificates) {
        String domainId = top.hcode.hoj.common.domain.DomainContext.getDomainId();
        for (Certificate c : certificates) c.setDomainId(domainId);
        certificateService.saveBatch(certificates);
    }

    public void updateCertificate(Certificate certificate) {
        certificateService.updateById(certificate);
    }

    public void deleteCertificate(Long id) {
        Certificate certificate = certificateService.getById(id);
        certificateService.removeById(id);
        if (certificate != null && StrUtil.isNotBlank(certificate.getFilePath()) && FileUtil.exist(certificate.getFilePath())) {
            FileUtil.del(certificate.getFilePath());
        }
    }
    
    public List<Certificate> getAllCertificates() {
        return certificateService.list(new QueryWrapper<Certificate>()
                .eq("domain_id", top.hcode.hoj.common.domain.DomainContext.getDomainId())
                .orderByDesc("id"));
    }

    public void downloadCertificate(Long id, HttpServletResponse response) {
        Certificate certificate = certificateService.getById(id);
        if (certificate == null) {
            return;
        }
        String filePath = certificate.getFilePath();
        if (!FileUtil.exist(filePath)) {
            return;
        }
        
        File file = new File(filePath);
        String fileName = certificate.getCertificateName() + filePath.substring(filePath.lastIndexOf("."));
        
        try (InputStream is = new BufferedInputStream(new FileInputStream(file));
             OutputStream os = new BufferedOutputStream(response.getOutputStream())) {
            
            response.setContentType("application/x-download");
            response.setHeader("Content-disposition", "attachment;filename=" + URLEncoder.encode(fileName, "UTF-8"));
            
            byte[] buffer = new byte[1024 * 10];
            int len;
            while ((len = is.read(buffer)) != -1) {
                os.write(buffer, 0, len);
            }
            os.flush();
        } catch (IOException e) {
            log.error("下载证书文件异常------------>", e);
        }
    }
}
