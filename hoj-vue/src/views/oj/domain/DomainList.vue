<template>
  <div class="domain-page">
    <el-card shadow="never">
      <div slot="header" class="head">
        <div>
          <span class="title">域广场（Domains）</span>
          <el-tag size="small" type="primary" style="margin-left:8px">当前域：{{ currentId }}</el-tag>
        </div>
        <div class="actions">
          <el-input v-model="keyword" placeholder="搜索域名称或 ID" size="small" clearable style="width:220px" @keyup.enter.native="load" @clear="load" />
          <el-button size="small" type="primary" plain @click="load">搜索</el-button>
          <el-button v-if="isSuperAdmin" size="small" type="success" icon="el-icon-plus" @click="openCreate">创建新域</el-button>
        </div>
      </div>

      <el-row :gutter="16" v-loading="loading">
        <el-col :xs="24" :sm="12" :md="8" v-for="d in domains" :key="d.id" style="margin-bottom:16px">
          <el-card :class="['d-card', { active: d.id === currentId }]" shadow="hover">
            <div class="d-head">
              <div>
                <div class="d-name">{{ d.name }}</div>
                <div class="d-id">ID: <code>{{ d.id }}</code></div>
              </div>
              <el-tag size="mini" :type="d.joinMode === 'PUBLIC' ? 'success' : (d.joinMode === 'INVITE' ? 'warning' : 'info')">
                {{ d.joinMode === 'PUBLIC' ? '公开' : (d.joinMode === 'INVITE' ? '邀请码' : '封闭') }}
              </el-tag>
            </div>
            <p class="d-desc">{{ d.bulletin || '暂无域简介' }}</p>
            <div class="d-meta">
              <span>成员 {{ d.memberCount }}</span>
              <span>题目 {{ d.problemCount }}</span>
              <el-tag v-if="d.role" size="mini" effect="plain">{{ roleLabel(d.role) }}</el-tag>
            </div>
            <div class="d-ops">
              <el-button v-if="d.id === currentId" size="mini" type="success" disabled>当前所在域</el-button>
              <el-button v-else-if="d.joined" size="mini" type="primary" @click="switchDomain(d.id)">切换到此域</el-button>
              <el-button v-else size="mini" type="warning" @click="join(d)">加入域</el-button>
              <el-button v-if="d.canManage" size="mini" plain @click="manageDomain(d.id)">域管理</el-button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </el-card>

    <el-dialog title="创建新域" :visible.sync="createVisible" width="520px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="域 ID"><el-input v-model="form.id" placeholder="小写字母/数字/横杠，如 noi 或 school_a" /></el-form-item>
        <el-form-item label="域名称"><el-input v-model="form.name" placeholder="如：信息学竞赛班" /></el-form-item>
        <el-form-item label="加入方式">
          <el-select v-model="form.joinMode" style="width:100%">
            <el-option value="PUBLIC" label="公开（任何人可自由加入）" />
            <el-option value="INVITE" label="邀请码加入" />
            <el-option value="CLOSED" label="封闭（仅域管理员手动添加）" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.joinMode === 'INVITE'" label="邀请码">
          <el-input v-model="form.inviteCode" placeholder="设置加入邀请码" />
        </el-form-item>
        <el-form-item label="域公告">
          <el-input type="textarea" :rows="3" v-model="form.bulletin" placeholder="域简介/公告" />
        </el-form-item>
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
  name: 'DomainList',
  data() {
    return {
      domains: [], loading: false, keyword: '',
      currentId: localStorage.getItem('currentDomainId') || 'system',
      createVisible: false,
      form: { id: '', name: '', joinMode: 'PUBLIC', inviteCode: '', bulletin: '' }
    }
  },
  computed: {
    ...mapGetters(['isSuperAdmin'])
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.getDomainList(this.keyword).then(res => {
        this.domains = (res.data && res.data.data) || []
        this.loading = false
      }, () => { this.loading = false })
    },
    roleLabel(r) {
      return { root: '超级管理员', admin: '管理员', problem_admin: '题目管理员', course_admin: '视频课程管理员', default_user: '普通用户' }[r] || r
    },
    switchDomain(id) {
      localStorage.setItem('currentDomainId', id)
      window.location.href = id === 'system' ? '/home' : `/d/${id}/home`
    },
    manageDomain(id) {
      localStorage.setItem('currentDomainId', id)
      window.location.href = id === 'system' ? '/domain/manage' : `/d/${id}/domain/manage`
    },
    join(d) {
      if (d.joinMode === 'INVITE') {
        this.$prompt('请输入该域的邀请码', '加入域 - ' + d.name).then(({ value }) => {
          return api.joinDomain({ domainId: d.id, inviteCode: value })
        }).then(() => {
          this.$message.success('加入成功')
          this.switchDomain(d.id)
        }).catch(() => {})
      } else {
        api.joinDomain({ domainId: d.id }).then(() => {
          this.$message.success('加入成功')
          this.switchDomain(d.id)
        })
      }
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
    }
  }
}
</script>

<style scoped>
.domain-page { max-width: 1180px; margin: 16px auto; padding: 0 12px; }
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.title { font-size: 18px; font-weight: 700; }
.actions { display: flex; gap: 8px; align-items: center; }
.d-card { border-radius: 10px; }
.d-card.active { border-color: #409eff; background: #f0f9ff; }
.d-head { display: flex; justify-content: space-between; align-items: flex-start; }
.d-name { font-size: 16px; font-weight: 700; color: #111827; }
.d-id { font-size: 12px; color: #6b7280; margin-top: 2px; }
.d-desc { font-size: 13px; color: #4b5563; min-height: 38px; margin: 10px 0; }
.d-meta { display: flex; gap: 12px; align-items: center; font-size: 12px; color: #6b7280; margin-bottom: 12px; }
.d-ops { display: flex; gap: 8px; }
</style>
