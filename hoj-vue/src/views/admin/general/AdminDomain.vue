<template>
  <div class="admin-domain">
    <el-card shadow="never">
      <div slot="header" class="head">
        <div>
          <span class="title">域管理中心</span>
          <el-tag size="small" type="primary" style="margin-left:8px">当前后台操作域：{{ currentDomainId }}</el-tag>
        </div>
        <div class="ops">
          <el-select v-model="currentDomainId" size="small" style="width:200px" @change="switchAdminDomain">
            <el-option v-for="d in domains" :key="d.id" :label="d.name + ' (' + d.id + ')'" :value="d.id" />
          </el-select>
          <el-button v-if="isSuperAdmin" size="small" type="success" icon="el-icon-plus" @click="openCreate">新建域</el-button>
        </div>
      </div>

      <el-tabs v-model="tab">
        <el-tab-pane label="域列表与权限" name="list">
          <el-table :data="domains" border size="small" v-loading="loading">
            <el-table-column prop="id" label="域 ID" width="130" />
            <el-table-column prop="name" label="域名称" min-width="160" />
            <el-table-column prop="joinMode" label="加入方式" width="100" />
            <el-table-column prop="memberCount" label="成员数" width="85" />
            <el-table-column prop="problemCount" label="题目数" width="85" />
            <el-table-column label="我的角色" width="130">
              <template slot-scope="s">
                <el-tag v-if="s.row.role" size="mini">{{ roleLabel(s.row.role) }}</el-tag>
                <span v-else style="color:#9ca3af">-</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220">
              <template slot-scope="s">
                <el-button size="mini" type="primary" plain @click="switchAdminDomain(s.row.id)">切换到此域</el-button>
                <el-button v-if="s.row.canManage" size="mini" @click="goManage(s.row.id)">设置/成员</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="跨域复制资源（题库/客观题/题单/视频课）" name="copy">
          <el-alert type="info" :closable="false" style="margin-bottom:12px"
            title="权限说明：仅默认域超级管理员，或同时担任源域与目标域超级管理员的操作者可执行跨域复制。" />
          <div class="bar">
            <span>源域：</span>
            <el-select v-model="copyForm.sourceDomainId" size="small" style="width:180px" @change="loadCopyList">
              <el-option v-for="d in domains" :key="d.id" :label="d.name + ' (' + d.id + ')'" :value="d.id" />
            </el-select>
            <span>→ 目标域：</span>
            <el-select v-model="copyForm.targetDomainId" size="small" style="width:180px">
              <el-option v-for="d in domains" :key="d.id" :label="d.name + ' (' + d.id + ')'" :value="d.id" />
            </el-select>
            <el-radio-group v-model="copyForm.type" size="small" @change="loadCopyList">
              <el-radio-button label="PROBLEM">主观编程题</el-radio-button>
              <el-radio-button label="QUIZ">客观题</el-radio-button>
              <el-radio-button label="QUIZ_PAPER">客观题套卷</el-radio-button>
              <el-radio-button label="TRAINING">题单课程</el-radio-button>
              <el-radio-button label="COURSE">视频课程</el-radio-button>
            </el-radio-group>
            <el-input v-model="copyForm.keyword" placeholder="按标题/题号筛选" size="small" style="width:180px" clearable @keyup.enter.native="loadCopyList" @clear="loadCopyList" />
            <el-button size="small" type="primary" plain @click="loadCopyList">筛选</el-button>
            <el-button size="small" type="danger" :disabled="!selectedIds.length" :loading="copying" @click="doCopy">
              复制选中 ({{ selectedIds.length }}) 到目标域
            </el-button>
          </div>
          <el-table :data="copyList" border size="small" v-loading="copyLoading" @selection-change="onSelChange">
            <el-table-column type="selection" width="48" />
            <el-table-column prop="id" label="ID" width="85" />
            <el-table-column prop="code" label="编号/类型" width="140" />
            <el-table-column prop="title" label="标题 / 题干" min-width="280" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog title="新建域（仅默认域超级管理员）" :visible.sync="createVisible" width="520px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="域 ID"><el-input v-model="form.id" placeholder="小写字母/数字/横杠，如 noi 或 school_a" /></el-form-item>
        <el-form-item label="域名称"><el-input v-model="form.name" placeholder="如：信息学竞赛域" /></el-form-item>
        <el-form-item label="加入方式">
          <el-select v-model="form.joinMode" style="width:100%">
            <el-option value="PUBLIC" label="公开" />
            <el-option value="INVITE" label="邀请码加入" />
            <el-option value="CLOSED" label="封闭" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.joinMode === 'INVITE'" label="邀请码"><el-input v-model="form.inviteCode" /></el-form-item>
        <el-form-item label="域公告"><el-input type="textarea" :rows="3" v-model="form.bulletin" /></el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">创建</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import api from '@/common/api'
import { mapGetters } from 'vuex'
export default {
  name: 'AdminDomain',
  data() {
    return {
      tab: 'list', loading: false, domains: [],
      currentDomainId: localStorage.getItem('currentDomainId') || 'system',
      createVisible: false,
      form: { id: '', name: '', joinMode: 'PUBLIC', inviteCode: '', bulletin: '' },
      copyForm: { sourceDomainId: 'system', targetDomainId: '', type: 'PROBLEM', keyword: '' },
      copyList: [], copyLoading: false, selectedIds: [], copying: false
    }
  },
  computed: {
    ...mapGetters(['isSuperAdmin'])
  },
  mounted() {
    this.load()
  },
  methods: {
    roleLabel(r) {
      return { root: '超级管理员', admin: '管理员', problem_admin: '题目管理员', course_admin: '视频课程管理员', default_user: '普通用户' }[r] || r
    },
    load() {
      this.loading = true
      api.getDomainList().then(res => {
        this.domains = (res.data && res.data.data) || []
        if (!this.copyForm.targetDomainId) {
          const other = this.domains.find(d => d.id !== this.copyForm.sourceDomainId)
          if (other) this.copyForm.targetDomainId = other.id
        }
        this.loading = false
        this.loadCopyList()
      }, () => { this.loading = false })
    },
    switchAdminDomain(id) {
      localStorage.setItem('currentDomainId', id)
      window.location.href = id === 'system' ? '/admin/domain' : `/d/${id}/admin/domain`
    },
    goManage(id) {
      localStorage.setItem('currentDomainId', id)
      window.location.href = id === 'system' ? '/domain/manage' : `/d/${id}/domain/manage`
    },
    openCreate() {
      this.form = { id: '', name: '', joinMode: 'PUBLIC', inviteCode: '', bulletin: '' }
      this.createVisible = true
    },
    submitCreate() {
      api.createDomain(this.form).then(() => {
        this.$message.success('新域创建成功')
        this.createVisible = false
        this.load()
      })
    },
    loadCopyList() {
      if (!this.copyForm.sourceDomainId) return
      this.copyLoading = true
      api.admin_listDomainCopy(this.copyForm).then(res => {
        this.copyList = (res.data && res.data.data) || []
        this.copyLoading = false
      }, err => {
        this.copyList = []
        this.copyLoading = false
        const msg = (err && err.data && err.data.msg) || '无权查看该源域资源（需要默认域超管或该域超管权限）'
        this.$message.error(msg)
      })
    },
    onSelChange(rows) {
      this.selectedIds = rows.map(r => r.id)
    },
    doCopy() {
      if (!this.copyForm.targetDomainId || this.copyForm.sourceDomainId === this.copyForm.targetDomainId) {
        return this.$message.warning('请选择不同的目标域')
      }
      this.copying = true
      api.admin_copyDomainResources({
        sourceDomainId: this.copyForm.sourceDomainId,
        targetDomainId: this.copyForm.targetDomainId,
        type: this.copyForm.type,
        ids: this.selectedIds
      }).then(res => {
        const n = (res.data && res.data.data && res.data.data.copied) || 0
        this.$message.success(`成功复制 ${n} 项资源到目标域`)
        this.copying = false
      }, () => { this.copying = false })
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.title { font-size: 16px; font-weight: 700; }
.ops, .bar { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; margin-bottom: 12px; }
</style>
