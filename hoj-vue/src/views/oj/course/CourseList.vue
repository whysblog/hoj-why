<template>
  <div class="mx-course">
    <section class="mx-hero">
      <h1>全部课程</h1>
      <p>共 {{ list.length }} 门课程</p>
      <div v-if="canManageCourses">
        <el-button type="primary" icon="el-icon-setting" @click="$router.push({ name: 'admin-course' })">视频课程管理</el-button>
      </div>
      <el-input v-model="keyword" placeholder="搜索课程" class="mx-search" clearable @keyup.enter.native="load" @clear="load" />
    </section>
    <div class="mx-wrap" v-loading="loading">
      <div class="mx-pills">
        <el-button v-for="c in categories" :key="c" round size="small"
          :type="c === cat ? 'primary' : 'default'" @click="cat = c; load()">{{ c }}</el-button>
      </div>
      <el-row :gutter="20">
        <el-col :xs="24" :sm="12" :md="8" :lg="6" v-for="c in list" :key="c.id">
          <el-card shadow="hover" :body-style="{ padding: 0 }" class="mx-card"
            @click.native="$router.push('/mx-course/' + c.id)">
            <div class="mx-thumb" :style="c.cover ? { backgroundImage: `url(${c.cover})` } : {}">{{ c.cover ? '' : '封面' }}</div>
            <div class="mx-body">
              <el-tag v-if="c.level" size="mini" type="success">{{ c.level }}</el-tag>
              <h3>{{ c.title }}</h3>
              <p class="mx-muted">{{ c.teacher }} · {{ c.lessons }} 课时 · {{ c.learners }} 人学习</p>
              <p class="mx-price">{{ c.price ? '¥' + c.price : '免费' }}</p>
            </div>
          </el-card>
        </el-col>
      </el-row>
      <el-empty v-if="!loading && !list.length" description="暂无课程" />
    </div>
  </div>
</template>

<script>
import api from '@/common/api'
export default {
  name: 'MxCourseList',
  data() {
    return { list: [], categories: ['全部', '入门', '基础', '提高', '进阶'], cat: '全部', keyword: '', loading: false }
  },
  computed: {
    canManageCourses() { return this.$store.getters.canManageCourses }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.getCourseList({ keyword: this.keyword, level: this.cat }).then(res => {
        this.list = res.data.data || []
        this.loading = false
      }, () => { this.loading = false })
    }
  }
}
</script>

<style scoped>
.mx-hero { background: linear-gradient(120deg, #1e1b4b, #0f766e); color: #fff; padding: 48px 16px; text-align: center; }
.mx-search { margin-top: 16px; width: min(420px, 90%); }
.mx-wrap { max-width: 1200px; margin: auto; padding: 24px 16px; }
.mx-pills { margin-bottom: 20px; }
.mx-card { cursor: pointer; margin-bottom: 20px; border-radius: 14px; overflow: hidden; }
.mx-thumb { aspect-ratio: 16/9; background: linear-gradient(135deg, #a7f3d0, #93c5fd) center/cover; display: flex; align-items: center; justify-content: center; color: #fff; font-weight: 700; }
.mx-body { padding: 14px 16px; }
.mx-muted { color: #6b7280; font-size: 14px; }
.mx-price { color: #ef4444; font-size: 20px; font-weight: 700; }
</style>
