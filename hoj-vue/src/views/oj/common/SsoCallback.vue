<template>
  <div style="min-height:60vh;display:flex;flex-direction:column;align-items:center;justify-content:center;color:#2563eb">
    <i class="el-icon-loading" style="font-size:32px;margin-bottom:12px"></i>
    <div>{{ statusText }}</div>
  </div>
</template>

<script>
export default {
  name: 'SsoCallback',
  data() {
    return { statusText: '正在完成 Akioi 单点登录...' }
  },
  mounted() {
    const code = this.$route.query.code
    if (!code) {
      this.$message.error('缺少 SSO 授权码')
      this.$router.replace('/home')
      return
    }
    this.$http.post('/api/oauth/sso-exchange', { code, client_id: 'akioi-oj' }).then(res => {
      const jwt = res.headers['authorization']
      if (res.data && res.data.status === 200 && jwt) {
        this.$store.commit('changeUserToken', jwt)
        this.$store.dispatch('setUserInfo', res.data.data)
        this.$message.success('Akioi 单点登录成功')
        this.$router.replace('/home')
      } else {
        this.$message.error((res.data && res.data.msg) || 'SSO 登录失败')
        this.$router.replace('/home')
      }
    }).catch(() => {
      this.$message.error('SSO 登录校验异常')
      this.$router.replace('/home')
    })
  }
}
</script>
