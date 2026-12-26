package top.hcode.hoj.common.domain;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.regex.Pattern;

@Component
public class DomainContextInterceptor implements HandlerInterceptor {

    private static final Pattern VALID_DOMAIN = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String domainId = request.getHeader(DomainContext.HEADER_DOMAIN_ID);
        if (domainId == null || domainId.trim().isEmpty()) {
            domainId = request.getParameter("domainId");
        }
        if (domainId != null && VALID_DOMAIN.matcher(domainId.trim()).matches()) {
            DomainContext.setDomainId(domainId.trim());
        } else {
            DomainContext.setDomainId(DomainContext.DEFAULT_DOMAIN);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        DomainContext.clear();
    }
}
