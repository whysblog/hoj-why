package top.hcode.hoj.controller.oj;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.dao.user.UserRoleEntityService;
import top.hcode.hoj.mapper.SsoClientMapper;
import top.hcode.hoj.pojo.entity.common.SsoClient;
import top.hcode.hoj.pojo.entity.user.Role;
import top.hcode.hoj.pojo.entity.user.UserInfo;
import top.hcode.hoj.shiro.AccountProfile;
import top.hcode.hoj.utils.JwtUtils;
import top.hcode.hoj.utils.RedisUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/oauth")
public class OAuth2SsoController {

    private static final String CODE_PREFIX = "akioi_oauth_code:";

    @Resource private SsoClientMapper ssoClientMapper;
    @Resource private UserInfoEntityService userInfoEntityService;
    @Resource private UserRoleEntityService userRoleEntityService;
    @Resource private RedisUtils redisUtils;
    @Resource private JwtUtils jwtUtils;

    private boolean isRedirectAllowed(SsoClient client, String redirectUri) {
        if (client == null || redirectUri == null || redirectUri.trim().isEmpty()) return false;
        String[] allowed = (client.getRedirectUris() == null ? "" : client.getRedirectUris()).split("[,\\r\\n]+");
        for (String u : allowed) {
            String trimmed = u.trim();
            if (!trimmed.isEmpty() && redirectUri.startsWith(trimmed)) return true;
        }
        return false;
    }

    /** Standard OIDC Discovery endpoint for Nextcloud / Grafana / Gitea / etc. */
    @GetMapping("/.well-known/openid-configuration")
    @AnonApi
    public Map<String, Object> discovery(HttpServletRequest req) {
        String base = req.getScheme() + "://" + req.getHeader("Host");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("issuer", base);
        m.put("authorization_endpoint", base + "/sso/login");
        m.put("token_endpoint", base + "/api/oauth/token");
        m.put("userinfo_endpoint", base + "/api/oauth/userinfo");
        m.put("response_types_supported", Collections.singletonList("code"));
        m.put("grant_types_supported", Collections.singletonList("authorization_code"));
        m.put("scopes_supported", Arrays.asList("openid", "profile", "email"));
        m.put("token_endpoint_auth_methods_supported", Arrays.asList("client_secret_post", "client_secret_basic"));
        return m;
    }

    @GetMapping("/client")
    @AnonApi
    public CommonResult<JSONObject> getClient(@RequestParam("client_id") String clientId) {
        SsoClient c = ssoClientMapper.selectById(clientId);
        if (c == null || !Boolean.TRUE.equals(c.getStatus())) {
            return CommonResult.errorResponse("未注册或已禁用的 SSO 应用", ResultStatus.NOT_FOUND);
        }
        return CommonResult.successResponse(new JSONObject()
                .set("clientId", c.getClientId())
                .set("name", c.getName())
                .set("autoApprove", Boolean.TRUE.equals(c.getAutoApprove())));
    }

    /** Issue one-time OAuth2 authorization code for currently authenticated Akioi user */
    @PostMapping("/authorize")
    @RequiresAuthentication
    public CommonResult<JSONObject> authorize(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        String clientId = String.valueOf(body.getOrDefault("client_id", "")).trim();
        String redirectUri = String.valueOf(body.getOrDefault("redirect_uri", "")).trim();
        String state = body.get("state") == null ? "" : String.valueOf(body.get("state"));

        SsoClient client = ssoClientMapper.selectById(clientId);
        if (client == null || !Boolean.TRUE.equals(client.getStatus())) {
            return CommonResult.errorResponse("无效的 client_id");
        }
        if (!isRedirectAllowed(client, redirectUri)) {
            return CommonResult.errorResponse("redirect_uri 不在白名单中", ResultStatus.FORBIDDEN);
        }

        AccountProfile profile = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        String code = IdUtil.fastSimpleUUID();
        String jwt = req.getHeader("Authorization");
        if (jwt == null || jwt.trim().isEmpty()) {
            jwt = jwtUtils.generateToken(profile.getUid());
        }
        JSONObject payload = new JSONObject()
                .set("uid", profile.getUid())
                .set("clientId", clientId)
                .set("redirectUri", redirectUri)
                .set("jwt", jwt);
        redisUtils.set(CODE_PREFIX + code, payload.toString(), 300); // 5 min TTL

        try {
            String sep = redirectUri.contains("?") ? "&" : "?";
            String target = redirectUri + sep + "code=" + URLEncoder.encode(code, "UTF-8");
            if (!state.isEmpty()) target += "&state=" + URLEncoder.encode(state, "UTF-8");
            return CommonResult.successResponse(new JSONObject().set("code", code).set("redirectUrl", target));
        } catch (Exception e) {
            return CommonResult.errorResponse("构建回调地址失败");
        }
    }

    /** Standard OAuth2 Token endpoint (supports both form-urlencoded and JSON) */
    @PostMapping("/token")
    @AnonApi
    public Map<String, Object> token(
            @RequestParam(value = "code", required = false) String pCode,
            @RequestParam(value = "client_id", required = false) String pClientId,
            @RequestParam(value = "client_secret", required = false) String pClientSecret,
            @RequestBody(required = false) Map<String, Object> body) {
        String code = pCode != null ? pCode : (body != null && body.get("code") != null ? String.valueOf(body.get("code")) : "");
        String clientId = pClientId != null ? pClientId : (body != null && body.get("client_id") != null ? String.valueOf(body.get("client_id")) : "");
        String clientSecret = pClientSecret != null ? pClientSecret : (body != null && body.get("client_secret") != null ? String.valueOf(body.get("client_secret")) : "");

        Map<String, Object> err = new LinkedHashMap<>();
        SsoClient client = ssoClientMapper.selectById(clientId);
        if (client == null || !Boolean.TRUE.equals(client.getStatus()) || !client.getClientSecret().equals(clientSecret)) {
            err.put("error", "invalid_client");
            err.put("error_description", "Invalid client_id or client_secret");
            return err;
        }
        Object raw = redisUtils.get(CODE_PREFIX + code);
        if (raw == null) {
            err.put("error", "invalid_grant");
            err.put("error_description", "Authorization code expired or invalid");
            return err;
        }
        redisUtils.del(CODE_PREFIX + code);
        JSONObject stored = new JSONObject(String.valueOf(raw));
        if (!clientId.equals(stored.getStr("clientId"))) {
            err.put("error", "invalid_grant");
            return err;
        }
        String uid = stored.getStr("uid");
        String jwt = stored.getStr("jwt");
        if (jwt == null || jwt.isEmpty()) jwt = jwtUtils.generateToken(uid);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("access_token", jwt);
        res.put("token_type", "Bearer");
        res.put("expires_in", 86400);
        res.put("scope", "openid profile email");
        return res;
    }

    /** Standard OIDC UserInfo endpoint (accepts Bearer <jwt> or raw <jwt>) */
    @GetMapping("/userinfo")
    @AnonApi
    public Map<String, Object> userinfo(HttpServletRequest req) {
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            auth = auth.substring(7).trim();
        }
        Map<String, Object> err = new LinkedHashMap<>();
        if (auth == null || auth.isEmpty()) {
            err.put("error", "invalid_token");
            return err;
        }
        io.jsonwebtoken.Claims claims = jwtUtils.getClaimByToken(auth);
        if (claims == null || jwtUtils.isTokenExpired(claims.getExpiration())) {
            err.put("error", "invalid_token");
            return err;
        }
        String uid = claims.getSubject();
        UserInfo u = userInfoEntityService.getById(uid);
        if (u == null) {
            err.put("error", "user_not_found");
            return err;
        }
        List<String> roles = userRoleEntityService.getRolesByUid(uid).stream()
                .map(Role::getRole).collect(Collectors.toList());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sub", u.getUuid());
        out.put("preferred_username", u.getUsername());
        out.put("username", u.getUsername());
        out.put("name", (u.getRealname() != null && !u.getRealname().isEmpty()) ? u.getRealname() : u.getUsername());
        out.put("nickname", u.getNickname());
        out.put("email", u.getEmail());
        out.put("picture", u.getAvatar());
        out.put("roles", roles);
        return out;
    }

    /** Admin: list / create / delete OAuth2 SSO clients (root only) */
    @GetMapping("/admin/clients")
    @RequiresAuthentication
    @RequiresRoles("root")
    public CommonResult<List<SsoClient>> listClients() {
        return CommonResult.successResponse(ssoClientMapper.selectList(new QueryWrapper<SsoClient>().orderByDesc("gmt_create")));
    }

    @PostMapping("/admin/client")
    @RequiresAuthentication
    @RequiresRoles("root")
    public CommonResult<SsoClient> saveClient(@RequestBody SsoClient body) {
        if (body.getClientId() == null || body.getClientId().trim().isEmpty()) {
            return CommonResult.errorResponse("clientId 不能为空");
        }
        if (body.getClientSecret() == null || body.getClientSecret().trim().isEmpty()) {
            body.setClientSecret(IdUtil.fastSimpleUUID());
        }
        if (body.getStatus() == null) body.setStatus(true);
        if (body.getAutoApprove() == null) body.setAutoApprove(true);
        if (ssoClientMapper.selectById(body.getClientId()) != null) {
            ssoClientMapper.updateById(body);
        } else {
            ssoClientMapper.insert(body);
        }
        return CommonResult.successResponse(body);
    }

    @DeleteMapping("/admin/client")
    @RequiresAuthentication
    @RequiresRoles("root")
    public CommonResult<Void> deleteClient(@RequestParam String clientId) {
        ssoClientMapper.deleteById(clientId);
        return CommonResult.successResponse("已删除");
    }

    /** Exchange OAuth2 code from standalone akioisso (port 8400) for native HOJ JWT + UserRolesVO */
    @PostMapping("/sso-exchange")
    @AnonApi
    public CommonResult<JSONObject> ssoExchange(@RequestBody Map<String, Object> body, javax.servlet.http.HttpServletResponse response) {
        String code = String.valueOf(body.getOrDefault("code", "")).trim();
        String clientId = String.valueOf(body.getOrDefault("client_id", "akioi-oj")).trim();
        if (code.isEmpty()) return CommonResult.errorResponse("缺少授权码 code");
        SsoClient client = ssoClientMapper.selectById(clientId);
        if (client == null || !Boolean.TRUE.equals(client.getStatus())) {
            return CommonResult.errorResponse("无效的 SSO 应用");
        }
        try {
            javax.net.ssl.TrustManager[] trustAll = new javax.net.ssl.TrustManager[]{
                new javax.net.ssl.X509TrustManager() {
                    public java.security.cert.X509Certificate[] getAcceptedIssuers() { return new java.security.cert.X509Certificate[0]; }
                    public void checkClientTrusted(java.security.cert.X509Certificate[] c, String a) {}
                    public void checkServerTrusted(java.security.cert.X509Certificate[] c, String a) {}
                }
            };
            javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLS");
            sc.init(null, trustAll, new java.security.SecureRandom());
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            javax.net.ssl.HttpsURLConnection.setDefaultHostnameVerifier((h, s) -> true);

            String ssoBase = "https://akioisso:8400";
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(ssoBase + "/token").openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            String reqJson = new JSONObject().set("code", code).set("client_id", clientId).set("client_secret", client.getClientSecret()).toString();
            try (java.io.OutputStream os = conn.getOutputStream()) { os.write(reqJson.getBytes("UTF-8")); }
            String tokenResp = cn.hutool.core.io.IoUtil.read(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8);
            JSONObject tokenObj = new JSONObject(tokenResp);
            String accessToken = tokenObj.getStr("access_token");
            if (accessToken == null || accessToken.isEmpty()) {
                return CommonResult.errorResponse("SSO 换取 Token 失败");
            }

            java.net.HttpURLConnection uConn = (java.net.HttpURLConnection) new java.net.URL(ssoBase + "/userinfo").openConnection();
            uConn.setRequestProperty("Authorization", "Bearer " + accessToken);
            String userResp = cn.hutool.core.io.IoUtil.read(uConn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8);
            JSONObject uObj = new JSONObject(userResp);
            String uid = uObj.getStr("sub");
            UserInfo u = userInfoEntityService.getById(uid);
            if (u == null) return CommonResult.errorResponse("用户不存在");

            String hojJwt = jwtUtils.generateToken(u.getUuid());
            response.setHeader("Authorization", hojJwt);
            response.setHeader("Access-Control-Expose-Headers", "Authorization");

            List<String> roles = userRoleEntityService.getRolesByUid(u.getUuid()).stream()
                    .map(Role::getRole).collect(Collectors.toList());
            JSONObject out = new JSONObject()
                    .set("uid", u.getUuid())
                    .set("username", u.getUsername())
                    .set("nickname", u.getNickname())
                    .set("realname", u.getRealname())
                    .set("phone", u.getPhone())
                    .set("email", u.getEmail())
                    .set("avatar", u.getAvatar())
                    .set("roleList", roles);
            return CommonResult.successResponse(out);
        } catch (Exception e) {
            return CommonResult.errorResponse("SSO 校验失败: " + e.getMessage());
        }
    }
}
