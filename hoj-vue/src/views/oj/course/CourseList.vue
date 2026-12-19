<template>
  <div class="mx-course">
    <section class="mx-hero">
      <h1>全部课程</h1>
      <p>共 {{ list.length }} 门课程</p>
      <el-input v-model="keyword" placeholder="搜索课程" class="mx-search" clearable @keyup.enter.native="load" @clear="load" />
    </section>
    <div class="mx-wrap" v-loading="loading">
      <div class="mx-pills" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
        <div>
          <el-button v-for="c in categories" :key="c" round size="small"
            :type="c === cat ? 'primary' : 'default'" @click="cat = c; load()">{{ c }}</el-button>
        </div>
        <div>
          <el-button round size="small" type="warning" plain icon="el-icon-ticket" @click="redeem">兑换课程</el-button>
          <el-button round size="small" plain @click="$router.push('/mx-course/user/courses')">我的课程</el-button>
        </div>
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
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.getCourseList({ keyword: this.keyword, level: this.cat }).then(res => {
        this.list = res.data.data || []
        this.loading = false
      }, () => { this.loading = false })
    },
    redeem() {
      this.$prompt('请输入课程兑换码（如 XXXX-XXXX-XXXX）', '兑换课程', {
        confirmButtonText: '立即兑换',
        cancelButtonText: '取消'
      }).then(({ value }) => api.redeemCourse(value)).then(res => {
        const d = res.data && res.data.data
        this.$message.success(`兑换成功：${d ? d.title : ''}`)
        if (d && d.cid) this.$router.push('/mx-course/' + d.cid)
      }).catch(() => {})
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
