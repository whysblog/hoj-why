<template>
  <div class="sso-wrap">
    <el-card class="sso-card" shadow="hover" v-loading="loading">
      <div class="sso-head">
        <img :src="logoUrl" class="sso-logo" alt="Akioi" />
        <h2>Akioi 统一单点登录 (SSO)</h2>
        <p v-if="clientName" class="sso-sub">即将授权登录：<strong>{{ clientName }}</strong></p>
        <p v-else class="sso-sub">使用你的 Akioi 账号登录全站应用</p>
      </div>

      <div v-if="autoRedirecting" style="text-align:center;padding:24px 0;color:#2563eb">
        <i class="el-icon-loading" style="font-size:24px"></i>
        <div style="margin-top:8px">已检测到 Akioi 登录态，正在自动授权跳转...</div>
      </div>

      <el-form v-else :model="form" @submit.native.prevent="doLogin">
        <el-form-item>
          <el-input v-model="form.username" prefix-icon="el-icon-user" placeholder="Akioi 用户名" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" prefix-icon="el-icon-lock" type="password" show-password placeholder="密码" @keyup.enter.native="doLogin" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" style="width:100%" :loading="submitting" @click="doLogin">登录并授权</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script>
import api from '@/common/api'
export default {
  name: 'SsoLogin',
  data() {
    return {
      logoUrl: require('@/assets/logo.png'),
      loading: false,
      submitting: false,
      autoRedirecting: false,
      clientName: '',
      form: { username: '', password: '' }
    }
  },
  computed: {
    clientId() { return this.$route.query.client_id || '' },
    redirectUri() { return this.$route.query.redirect_uri || '' },
    state() { return this.$route.query.state || '' }
  },
  mounted() {
    if (this.clientId) {
      this.$http.get('/api/oauth/client', { params: { client_id: this.clientId } }).then(res => {
        if (res.data && res.data.status === 200 && res.data.data) {
          this.clientName = res.data.data.name
        }
      }).catch(() => {})
    }
    const token = localStorage.getItem('token')
    if (token && this.clientId && this.redirectUri) {
      this.autoRedirecting = true
      this.authorizeAndRedirect()
    }
  },
  methods: {
    authorizeAndRedirect() {
      this.$http.post('/api/oauth/authorize', {
        client_id: this.clientId,
        redirect_uri: this.redirectUri,
        state: this.state
      }).then(res => {
        if (res.data && res.data.status === 200 && res.data.data && res.data.data.redirectUrl) {
          window.location.replace(res.data.data.redirectUrl)
        } else {
          this.autoRedirecting = false
          this.$message.error((res.data && res.data.msg) || 'SSO 授权失败')
        }
      }).catch(() => {
        this.autoRedirecting = false
      })
    },
    doLogin() {
      if (!this.form.username.trim() || !this.form.password) {
        return this.$message.warning('请输入用户名和密码')
      }
      this.submitting = true
      api.login(this.form).then(res => {
        const jwt = res.headers['authorization']
        if (jwt) {
          this.$store.commit('changeUserToken', jwt)
          this.$store.dispatch('setUserInfo', res.data.data)
        }
        this.submitting = false
        if (this.clientId && this.redirectUri) {
          this.autoRedirecting = true
          this.authorizeAndRedirect()
        } else {
          this.$router.replace('/home')
        }
      }, () => {
        this.submitting = false
      })
    }
  }
}
</script>

<style scoped>
.sso-wrap { min-height: calc(100vh - 140px); display: flex; align-items: center; justify-content: center; padding: 20px; }
.sso-card { width: 100%; max-width: 400px; border-radius: 14px; }
.sso-head { text-align: center; margin-bottom: 20px; }
.sso-logo { height: 52px; margin-bottom: 8px; }
.sso-head h2 { margin: 0 0 6px; font-size: 20px; color: #0f172a; }
.sso-sub { margin: 0; font-size: 13px; color: #64748b; }
</style>
