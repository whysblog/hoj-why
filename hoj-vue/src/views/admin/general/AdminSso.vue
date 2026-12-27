<template>
  <div class="admin-sso">
    <el-card shadow="never">
      <div slot="header" class="head">
        <span class="title">Akioi 单点登录中心（OAuth2 / OIDC）</span>
        <el-button type="primary" size="small" icon="el-icon-plus" @click="openEdit({})">注册新应用</el-button>
      </div>

      <el-alert type="info" :closable="false" style="margin-bottom:14px">
        <div slot="title" style="font-size:13px;line-height:1.8">
          <div><b>OIDC Discovery：</b><code>{{ origin }}/api/oauth/.well-known/openid-configuration</code></div>
          <div><b>Authorization URL：</b><code>{{ origin }}/sso/login</code> · <b>Token URL：</b><code>{{ origin }}/api/oauth/token</code> · <b>UserInfo URL：</b><code>{{ origin }}/api/oauth/userinfo</code></div>
        </div>
      </el-alert>

      <el-table :data="clients" border size="small" v-loading="loading">
        <el-table-column prop="clientId" label="Client ID" width="160" />
        <el-table-column prop="name" label="应用名称" width="170" />
        <el-table-column prop="clientSecret" label="Client Secret" min-width="200" />
        <el-table-column prop="redirectUris" label="回调白名单" min-width="240" show-overflow-tooltip />
        <el-table-column label="状态" width="80">
          <template slot-scope="s">
            <el-tag size="mini" :type="s.row.status ? 'success' : 'info'">{{ s.row.status ? '启用' : '禁用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template slot-scope="s">
            <el-button size="mini" @click="openEdit(s.row)">编辑</el-button>
            <el-button size="mini" type="danger" @click="del(s.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog title="配置 OAuth2 / OIDC 应用" :visible.sync="visible" width="540px">
      <el-form :model="form" label-width="105px">
        <el-form-item label="Client ID"><el-input v-model="form.clientId" placeholder="如 nextcloud / wiki" /></el-form-item>
        <el-form-item label="应用名称"><el-input v-model="form.name" placeholder="如 Akioi 网盘" /></el-form-item>
        <el-form-item label="Client Secret"><el-input v-model="form.clientSecret" placeholder="留空自动生成随机密钥" /></el-form-item>
        <el-form-item label="回调白名单">
          <el-input type="textarea" :rows="3" v-model="form.redirectUris" placeholder="每行或逗号分隔，如 https://fastdownload.akioi.top/apps/user_oidc/code" />
        </el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.status" /></el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
export default {
  name: 'AdminSso',
  data() {
    return {
      origin: window.location.origin,
      loading: false, clients: [], visible: false,
      form: { clientId: '', name: '', clientSecret: '', redirectUris: '', status: true, autoApprove: true }
    }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      this.$http.get('/api/oauth/admin/clients').then(res => {
        this.clients = (res.data && res.data.data) || []
        this.loading = false
      }, () => { this.loading = false })
    },
    openEdit(row) {
      this.form = Object.assign({ clientId: '', name: '', clientSecret: '', redirectUris: '', status: true, autoApprove: true }, row)
      this.visible = true
    },
    save() {
      this.$http.post('/api/oauth/admin/client', this.form).then(() => {
        this.$message.success('已保存')
        this.visible = false
        this.load()
      })
    },
    del(row) {
      this.$confirm('确定删除应用 ' + row.name + ' 吗？', '提示', { type: 'warning' }).then(() => {
        return this.$http.delete('/api/oauth/admin/client', { params: { clientId: row.clientId } })
      }).then(() => {
        this.$message.success('已删除')
        this.load()
      }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 16px; font-weight: 700; }
</style>
