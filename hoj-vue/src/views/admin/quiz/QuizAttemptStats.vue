<template>
  <div class="qa-admin">
    <el-card>
      <div slot="header" class="head">
        <span>客观题答题情况</span>
        <div class="filters">
          <el-select v-model="gid" filterable remote clearable size="small" style="width:220px"
            placeholder="按团队筛选(可搜索)" :remote-method="searchGroups"
            @visible-change="v => v && searchGroups('')" @change="onFilter">
            <el-option v-for="g in groups" :key="g.id" :label="`#${g.id} ${g.name}`" :value="g.id" />
          </el-select>
          <el-select v-model="kind" size="small" style="width:110px" @change="onFilter">
            <el-option label="全部类型" value="all" />
            <el-option label="单题" value="quiz" />
            <el-option label="套卷" value="paper" />
          </el-select>
          <el-input v-model="keyword" size="small" style="width:200px" clearable
            placeholder="搜用户名 / 姓名 / 标题" @keyup.enter.native="onFilter" @clear="onFilter" />
          <el-button type="primary" size="small" @click="onFilter">查询</el-button>
        </div>
      </div>

      <el-table :data="records" v-loading="loading" border size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" width="130" />
        <el-table-column prop="realname" label="真实姓名" width="110" />
        <el-table-column label="类型" width="80">
          <template slot-scope="s">
            <el-tag size="mini" :type="s.row.kind === 'paper' ? 'primary' : 'success'">
              {{ s.row.kind === 'paper' ? '套卷' : '单题' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="题目 / 套卷标题" min-width="220" show-overflow-tooltip />
        <el-table-column label="得分" width="110">
          <template slot-scope="s">
            <strong :style="{ color: s.row.maxScore && s.row.score >= s.row.maxScore ? '#16a34a' : '#1f2937' }">
              {{ s.row.score }} / {{ s.row.maxScore }}
            </strong>
          </template>
        </el-table-column>
        <el-table-column label="正确题数" width="100">
          <template slot-scope="s">{{ s.row.correctCount }} / {{ s.row.questionCount }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="180">
          <template slot-scope="s">{{ s.row.gmtCreate | localtime }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination background layout="total, prev, pager, next"
          :current-page="currentPage" :page-size="limit" :total="total"
          @current-change="p => { currentPage = p; load() }" />
      </div>
    </el-card>
  </div>
</template>

<script>
import api from '@/common/api'

export default {
  name: 'AdminQuizAttemptStats',
  data() {
    return {
      records: [], total: 0, currentPage: 1, limit: 20, loading: false,
      gid: null, kind: 'all', keyword: '', groups: []
    }
  },
  mounted() {
    this.searchGroups('')
    this.load()
  },
  methods: {
    searchGroups(q) {
      api.admin_getQuizAttemptGroups(q).then(res => {
        this.groups = (res.data && res.data.data) || []
      }).catch(() => {})
    },
    onFilter() {
      this.currentPage = 1
      this.load()
    },
    load() {
      this.loading = true
      const params = { currentPage: this.currentPage, limit: this.limit, kind: this.kind }
      if (this.gid) params.gid = this.gid
      if (this.keyword) params.keyword = this.keyword
      api.admin_getQuizAttempts(params).then(res => {
        const d = (res.data && res.data.data) || {}
        this.records = d.records || []
        this.total = d.total || 0
        this.loading = false
      }, () => { this.loading = false })
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.filters { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.pager { margin-top: 16px; text-align: right; }
</style>
