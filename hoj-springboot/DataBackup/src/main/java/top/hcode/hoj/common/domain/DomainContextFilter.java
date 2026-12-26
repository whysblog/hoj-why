package top.hcode.hoj.common.domain;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DomainContextFilter extends OncePerRequestFilter {

    private static final Pattern VALID_DOMAIN = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String domainId = request.getHeader(DomainContext.HEADER_DOMAIN_ID);
            if (domainId == null || domainId.trim().isEmpty()) {
                domainId = request.getParameter("domainId");
            }
            if (domainId != null && VALID_DOMAIN.matcher(domainId.trim()).matches()) {
                DomainContext.setDomainId(domainId.trim());
            } else {
                DomainContext.setDomainId(DomainContext.DEFAULT_DOMAIN);
            }
            filterChain.doFilter(request, response);
        } finally {
            DomainContext.clear();
        }
    }
}
