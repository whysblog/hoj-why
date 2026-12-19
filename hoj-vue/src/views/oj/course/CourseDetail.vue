<template>
  <div class="mx-wrap" v-loading="loading">
    <template v-if="course">
      <el-breadcrumb separator="/" style="margin-bottom:16px">
        <el-breadcrumb-item :to="{ path: '/mx-course' }">课程</el-breadcrumb-item>
        <el-breadcrumb-item>{{ course.title }}</el-breadcrumb-item>
      </el-breadcrumb>
      <el-row :gutter="20">
        <el-col :xs="24" :md="16">
          <el-card>
            <div class="mx-thumb" :style="course.cover ? { backgroundImage: `url(${course.cover})` } : {}">{{ course.cover ? '' : '封面' }}</div>
            <h1 class="mx-title">{{ course.title }}</h1>
            <p class="mx-muted">{{ course.teacher }} · {{ course.totalLessons }} 课时 · 已学 {{ course.doneLessons }}</p>
            <h3>课程介绍</h3>
            <p style="white-space:pre-wrap">{{ course.description }}</p>
            <h3>课程目录</h3>
            <el-collapse :value="openSections">
              <el-collapse-item v-for="s in course.sections" :key="s.id" :name="s.id" :title="s.title">
                <div v-for="l in s.lessons" :key="l.id" class="mx-lesson">
                  <a @click="openLesson(l)">
                    <i :class="l.locked ? 'el-icon-lock' : (l.done ? 'el-icon-circle-check' : 'el-icon-video-play')"></i>
                    {{ l.title }}
                  </a>
                  <el-tag v-if="l.freePreview" size="mini" type="warning">试看</el-tag>
                </div>
              </el-collapse-item>
            </el-collapse>
          </el-card>
        </el-col>
        <el-col :xs="24" :md="8">
          <el-card class="mx-side">
            <p class="mx-price">{{ course.price ? '¥' + course.price : '免费' }}</p>
            <el-button v-if="course.hasAccess" type="primary" style="width:100%" @click="start">开始学习</el-button>
            <el-button v-else-if="canSelfEnroll" type="primary" style="width:100%" @click="enroll">免费加入</el-button>
            <template v-else>
              <el-button type="warning" style="width:100%;margin-bottom:8px" icon="el-icon-ticket" @click="redeem">使用兑换码兑换</el-button>
              <el-alert type="info" :closable="false" title="该课程需由管理员分配或使用兑换码学习" />
            </template>
          </el-card>
          <el-card class="mx-side" style="text-align:center">
            <h3>{{ course.teacher }}</h3>
            <p class="mx-muted">讲师</p>
          </el-card>
        </el-col>
      </el-row>
    </template>
  </div>
</template>

<script>
import api from '@/common/api'
export default {
  name: 'MxCourseDetail',
  data() { return { course: null, loading: false } },
  computed: {
    openSections() { return this.course ? this.course.sections.map(s => s.id) : [] },
    canSelfEnroll() { return this.course && this.course.accessType === 'FREE' && !this.course.price }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.getCourseDetail(this.$route.params.id).then(res => {
        this.course = res.data.data
        this.loading = false
      }, () => { this.loading = false })
    },
    firstLesson() {
      for (const s of this.course.sections) for (const l of s.lessons) if (!l.locked) return l
      return null
    },
    start() {
      const l = this.firstLesson()
      if (l) this.openLesson(l)
      else this.$message.warning('暂无课时')
    },
    openLesson(l) {
      if (l.locked) return this.$message.warning('请先获得课程学习权限')
      this.$router.push(`/mx-course/${this.course.id}/learning/${l.id}`)
    },
    enroll() {
      api.enrollCourse(this.course.id).then(() => { this.$message.success('已加入'); this.load() })
    },
    redeem() {
      this.$prompt('请输入课程兑换码（如 XXXX-XXXX-XXXX）', '兑换课程', {
        confirmButtonText: '立即兑换',
        cancelButtonText: '取消'
      }).then(({ value }) => api.redeemCourse(value)).then(res => {
        const d = res.data && res.data.data
        this.$message.success(`兑换成功：${d ? d.title : ''}`)
        this.load()
      }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.mx-wrap { max-width: 1200px; margin: auto; padding: 24px 16px; }
.mx-thumb { aspect-ratio: 16/9; background: linear-gradient(135deg, #a7f3d0, #93c5fd) center/cover; display: flex; align-items: center; justify-content: center; color: #fff; font-weight: 700; border-radius: 12px; }
.mx-title { margin: 14px 0 6px; }
.mx-muted { color: #6b7280; font-size: 14px; }
.mx-price { color: #ef4444; font-size: 24px; font-weight: 700; }
.mx-side { margin-bottom: 16px; }
.mx-lesson { padding: 6px 0 6px 12px; cursor: pointer; }
</style>
