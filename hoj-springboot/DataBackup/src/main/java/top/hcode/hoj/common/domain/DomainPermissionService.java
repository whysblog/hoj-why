package top.hcode.hoj.common.domain;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.springframework.stereotype.Service;
import top.hcode.hoj.mapper.DomainMapper;
import top.hcode.hoj.mapper.DomainMemberMapper;
import top.hcode.hoj.mapper.DomainResourceRefMapper;
import top.hcode.hoj.pojo.entity.domain.Domain;
import top.hcode.hoj.pojo.entity.domain.DomainMember;
import top.hcode.hoj.pojo.entity.domain.DomainResourceRef;
import top.hcode.hoj.shiro.AccountProfile;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DomainPermissionService {

    public static final String ROLE_OWNER = "root";
    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_PROBLEM_ADMIN = "problem_admin";
    public static final String ROLE_COURSE_ADMIN = "course_admin";
    public static final String ROLE_MEMBER = "default_user";

    public static final String REF_PROBLEM = "PROBLEM";
    public static final String REF_TRAINING = "TRAINING";

    @Resource
    private DomainMapper domainMapper;
    @Resource
    private DomainMemberMapper domainMemberMapper;
    @Resource
    private DomainResourceRefMapper domainResourceRefMapper;

    public String currentUid() {
        Object principal = SecurityUtils.getSubject().getPrincipal();
        return principal instanceof AccountProfile ? ((AccountProfile) principal).getUid() : null;
    }

    public boolean isGlobalRoot() {
        return SecurityUtils.getSubject().hasRole("root");
    }

    public boolean isGlobalAdmin() {
        return SecurityUtils.getSubject().hasRole("root") || SecurityUtils.getSubject().hasRole("admin");
    }

    public String getRole(String domainId, String uid) {
        if (uid == null || domainId == null) return null;
        if (isGlobalRoot()) return ROLE_OWNER;
        DomainMember m = domainMemberMapper.selectOne(
                new QueryWrapper<DomainMember>().eq("domain_id", domainId).eq("uid", uid).last("limit 1"));
        if (m != null) return m.getRole();
        if (DomainContext.DEFAULT_DOMAIN.equals(domainId)) {
            if (SecurityUtils.getSubject().hasRole("admin")) return ROLE_ADMIN;
            if (SecurityUtils.getSubject().hasRole("problem_admin")) return ROLE_PROBLEM_ADMIN;
            return ROLE_MEMBER;
        }
        return null;
    }

    public boolean canManageDomain(String domainId) {
        if (isGlobalRoot()) return true;
        String uid = currentUid();
        String role = getRole(domainId, uid);
        return ROLE_OWNER.equals(role) || ROLE_ADMIN.equals(role);
    }

    public boolean canManageProblems(String domainId) {
        if (canManageDomain(domainId)) return true;
        String uid = currentUid();
        String role = getRole(domainId, uid);
        return ROLE_PROBLEM_ADMIN.equals(role);
    }

    public boolean canManageCurrentDomain() {
        return canManageDomain(DomainContext.getDomainId());
    }

    public boolean canManageCurrentProblems() {
        return canManageProblems(DomainContext.getDomainId());
    }

    public Set<Long> getReferencedIds(String domainId, String resourceType) {
        if (domainId == null || DomainContext.DEFAULT_DOMAIN.equals(domainId)) {
            return Collections.emptySet();
        }
        List<DomainResourceRef> refs = domainResourceRefMapper.selectList(
                new QueryWrapper<DomainResourceRef>()
                        .eq("domain_id", domainId)
                        .eq("resource_type", resourceType));
        return refs.stream().map(DomainResourceRef::getResourceId).collect(Collectors.toSet());
    }

    public Domain getDomainOrDefault(String domainId) {
        Domain d = domainMapper.selectById(domainId);
        if (d == null) {
            d = domainMapper.selectById(DomainContext.DEFAULT_DOMAIN);
        }
        if (d == null) {
            d = new Domain().setId(DomainContext.DEFAULT_DOMAIN).setName("默认域").setJoinMode("PUBLIC").setStatus(true);
        }
        return d;
    }
}
