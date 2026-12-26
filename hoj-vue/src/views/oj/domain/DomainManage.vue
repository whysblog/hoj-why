<template>
  <div class="dm-page" v-loading="loading">
    <el-card shadow="never" v-if="domain">
      <div slot="header" class="head">
        <div>
          <span class="title">域管理 - {{ domain.name }}</span>
          <el-tag size="small" style="margin-left:8px">{{ domain.id }}</el-tag>
        </div>
        <el-button size="small" @click="$router.push('/domains')">返回域广场</el-button>
      </div>

      <el-alert v-if="!domain.canManage && !domain.canManageProblems" type="error" :closable="false"
        title="无权管理当前域" description="你当前不是该域的超级管理员、管理员或题目管理员，无法进行域管理操作。" />
      <el-tabs v-else v-model="tab">
        <el-tab-pane label="域信息设置" name="settings" v-if="domain.canManage">
          <el-form :model="form" label-width="95px" style="max-width:600px">
            <el-form-item label="域 ID"><el-input :value="domain.id" disabled /></el-form-item>
            <el-form-item label="域名称"><el-input v-model="form.name" /></el-form-item>
            <el-form-item label="加入方式">
              <el-select v-model="form.joinMode" style="width:100%">
                <el-option value="PUBLIC" label="公开（自由加入）" />
                <el-option value="INVITE" label="邀请码加入" />
                <el-option value="CLOSED" label="封闭（仅管理员添加）" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="form.joinMode === 'INVITE'" label="邀请码">
              <el-input v-model="form.inviteCode" />
            </el-form-item>
            <el-form-item label="域公告/简介">
              <el-input type="textarea" :rows="4" v-model="form.bulletin" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveSettings">保存域设置</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="域成员与权限" name="members" v-if="domain.canManage">
          <div class="bar">
            <el-input v-model="addForm.username" placeholder="输入用户名" size="small" style="width:200px" />
            <el-select v-model="addForm.role" size="small" style="width:160px">
              <el-option value="default_user" label="普通用户" />
              <el-option value="course_admin" label="视频课程管理员" />
              <el-option value="problem_admin" label="题目管理员" />
              <el-option value="admin" label="管理员" />
              <el-option value="root" label="超级管理员" />
            </el-select>
            <el-button type="primary" size="small" @click="addMember">添加 / 更新成员</el-button>
          </div>
          <el-table :data="members" border size="small">
            <el-table-column prop="username" label="用户名" width="160" />
            <el-table-column prop="realname" label="真实姓名" width="140" />
            <el-table-column prop="nickname" label="昵称" />
            <el-table-column label="域内角色" width="180">
              <template slot-scope="s">
                <el-select v-model="s.row.role" size="mini" @change="changeRole(s.row)">
                  <el-option value="default_user" label="普通用户" />
                  <el-option value="course_admin" label="视频课程管理员" />
                  <el-option value="problem_admin" label="题目管理员" />
                  <el-option value="admin" label="管理员" />
                  <el-option value="root" label="超级管理员" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template slot-scope="s">
                <el-button size="mini" type="danger" @click="removeMember(s.row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="引用默认域资源（共享）" name="refs" v-if="domain.id !== 'system' && domain.canManageProblems">
          <div class="bar">
            <el-radio-group v-model="refType" size="small" @change="loadRefs">
              <el-radio-button label="PROBLEM">共享题目</el-radio-button>
              <el-radio-button label="TRAINING">共享题单</el-radio-button>
            </el-radio-group>
            <el-input v-model="refKw" placeholder="搜索默认域题目/题单" size="small" style="width:240px" clearable @keyup.enter.native="loadRefs" @clear="loadRefs" />
            <el-button size="small" type="primary" plain @click="loadRefs">搜索默认域</el-button>
          </div>
          <el-table :data="candidates" border size="small">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column v-if="refType === 'PROBLEM'" prop="problemId" label="题号" width="120" />
            <el-table-column prop="title" label="标题" min-width="240" />
            <el-table-column label="状态" width="140">
              <template slot-scope="s">
                <el-button v-if="s.row.referenced" size="mini" type="danger" plain @click="unRef(s.row)">取消引用</el-button>
                <el-button v-else size="mini" type="success" @click="doRef(s.row)">引用到当前域</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script>
import api from '@/common/api'
export default {
  name: 'DomainManage',
  data() {
    return {
      loading: false, domain: null, tab: 'settings',
      form: {}, members: [], addForm: { username: '', role: 'default_user' },
      refType: 'PROBLEM', refKw: '', candidates: []
    }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.getCurrentDomain().then(res => {
        this.domain = res.data.data
        this.form = {
          name: this.domain.name,
          joinMode: this.domain.joinMode || 'PUBLIC',
          inviteCode: this.domain.inviteCode || '',
          bulletin: this.domain.bulletin || ''
        }
        this.loading = false
        if (this.domain.canManage) this.loadMembers()
        if (this.domain.id !== 'system' && this.domain.canManageProblems) this.loadRefs()
      }, () => { this.loading = false })
    },
    saveSettings() {
      api.updateDomainSettings(this.form).then(() => {
        this.$message.success('域设置已保存')
        this.load()
      })
    },
    loadMembers() {
      api.getDomainMembers().then(res => { this.members = res.data.data || [] })
    },
    addMember() {
      if (!this.addForm.username.trim()) return this.$message.warning('请输入用户名')
      api.addDomainMember(this.addForm).then(() => {
        this.$message.success('操作成功')
        this.addForm.username = ''
        this.loadMembers()
      })
    },
    changeRole(row) {
      api.updateDomainMemberRole({ uid: row.uid, role: row.role }).then(() => {
        this.$message.success('角色已更新')
      })
    },
    removeMember(row) {
      api.removeDomainMember(row.uid).then(() => {
        this.$message.success('已移除')
        this.loadMembers()
      })
    },
    loadRefs() {
      api.getDomainRefs(this.refType, this.refKw).then(res => {
        this.candidates = (res.data.data && res.data.data.candidates) || []
      })
    },
    doRef(row) {
      api.addDomainRef(this.refType, row.id).then(() => {
        this.$message.success('已引用到当前域')
        this.loadRefs()
      })
    },
    unRef(row) {
      api.removeDomainRef(this.refType, row.id).then(() => {
        this.$message.success('已取消引用')
        this.loadRefs()
      })
    }
  }
}
</script>

<style scoped>
.dm-page { max-width: 1080px; margin: 16px auto; padding: 0 12px; }
.head { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 18px; font-weight: 700; }
.bar { display: flex; gap: 8px; align-items: center; margin-bottom: 14px; flex-wrap: wrap; }
</style>
