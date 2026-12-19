<template>
  <div class="mx-wrap">
    <h2>我的课程</h2>
    <el-row :gutter="12" class="mx-kpis">
      <el-col :xs="12" :sm="6"><div class="mx-kpi"><b>{{ list.length }}</b><br>全部</div></el-col>
      <el-col :xs="12" :sm="6"><div class="mx-kpi"><b>{{ count(x => x.doneLessons > 0 && x.doneLessons < x.totalLessons) }}</b><br>学习中</div></el-col>
      <el-col :xs="12" :sm="6"><div class="mx-kpi"><b>{{ count(x => x.totalLessons > 0 && x.doneLessons >= x.totalLessons) }}</b><br>已完成</div></el-col>
      <el-col :xs="12" :sm="6"><div class="mx-kpi"><b>{{ count(x => x.doneLessons === 0) }}</b><br>未开始</div></el-col>
    </el-row>
    <el-row :gutter="20" v-loading="loading">
      <el-col :xs="24" :sm="12" :md="8" v-for="c in list" :key="c.id">
        <el-card class="mx-card" shadow="hover" @click.native="$router.push('/mx-course/' + c.id)">
          <h3>{{ c.title }}</h3>
          <p class="mx-muted">{{ c.doneLessons }} / {{ c.totalLessons }} 课时 ·
            <span v-if="c.expireTime">有效期至 {{ c.expireTime | localtime }}</span><span v-else>永久有效</span></p>
          <el-progress :percentage="pct(c)" />
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && !list.length" description="暂无课程">
      <el-button type="primary" @click="$router.push('/mx-course')">去选课</el-button>
    </el-empty>
  </div>
</template>

<script>
import api from '@/common/api'
export default {
  name: 'MxCourseUser',
  data() { return { list: [], loading: false } },
  mounted() {
    this.loading = true
    api.getMyCourses().then(res => { this.list = res.data.data || []; this.loading = false }, () => { this.loading = false })
  },
  methods: {
    count(fn) { return this.list.filter(fn).length },
    pct(c) { return c.totalLessons ? Math.round(c.doneLessons * 100 / c.totalLessons) : 0 }
  }
}
</script>

<style scoped>
.mx-wrap { max-width: 1200px; margin: auto; padding: 24px 16px; }
.mx-kpis { margin: 16px 0; }
.mx-kpi { padding: 14px; border-radius: 12px; background: #f8fafc; text-align: center; margin-bottom: 8px; }
.mx-kpi b { font-size: 22px; }
.mx-card { cursor: pointer; margin-bottom: 16px; }
.mx-muted { color: #6b7280; font-size: 14px; }
</style>
