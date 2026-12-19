<template>
  <div class="sw-wrap">
    <section class="sw-hero">
      <h1>常用软件下载</h1>
      <p>编程竞赛与信息科技常用开发环境、编译器及实用工具</p>
      <el-input v-model="keyword" placeholder="搜索软件名称或简介" class="sw-search" clearable prefix-icon="el-icon-search" />
    </section>
    <div class="sw-body" v-loading="loading">
      <div class="sw-cats" v-if="categories.length > 1">
        <el-button v-for="c in categories" :key="c" round size="small"
          :type="c === activeCat ? 'primary' : 'default'" @click="activeCat = c">{{ c }}</el-button>
      </div>
      <el-row :gutter="20">
        <el-col :xs="24" :sm="12" :md="8" v-for="item in filtered" :key="item.id">
          <el-card shadow="hover" class="sw-card">
            <div class="sw-top">
              <div>
                <h3 class="sw-name">{{ item.name }}</h3>
                <div class="sw-tags">
                  <el-tag v-if="item.version" size="mini" type="info">v{{ item.version }}</el-tag>
                  <el-tag v-if="item.category" size="mini" type="success">{{ item.category }}</el-tag>
                </div>
              </div>
              <el-button type="primary" size="small" icon="el-icon-download" @click="download(item)">下载</el-button>
            </div>
            <p class="sw-desc">{{ item.description || '暂无简介' }}</p>
            <div class="sw-meta">
              <span>{{ fmtSize(item.fileSize) }}</span>
              <span>已下载 {{ item.downloads || 0 }} 次</span>
            </div>
          </el-card>
        </el-col>
      </el-row>
      <el-empty v-if="!loading && !filtered.length" description="暂无软件" />
    </div>
  </div>
</template>

<script>
import api from '@/common/api'

export default {
  name: 'SoftwareDownload',
  data() {
    return { list: [], loading: false, keyword: '', activeCat: '全部' }
  },
  computed: {
    categories() {
      const set = new Set(['全部'])
      this.list.forEach(x => { if (x.category) set.add(x.category) })
      return Array.from(set)
    },
    filtered() {
      const kw = (this.keyword || '').trim().toLowerCase()
      return this.list.filter(x => {
        if (this.activeCat !== '全部' && x.category !== this.activeCat) return false
        if (!kw) return true
        return (x.name || '').toLowerCase().includes(kw) || (x.description || '').toLowerCase().includes(kw)
      })
    }
  },
  mounted() {
    this.loading = true
    api.getSoftwareList().then(res => {
      this.list = (res.data && res.data.data) || []
      this.loading = false
    }, () => { this.loading = false })
  },
  methods: {
    fmtSize(n) {
      n = Number(n) || 0
      if (!n) return '外链'
      if (n >= 1048576) return (n / 1048576).toFixed(1) + ' MB'
      if (n >= 1024) return (n / 1024).toFixed(0) + ' KB'
      return n + ' B'
    },
    download(item) {
      window.open('/api/software/download/' + item.id, '_blank')
      item.downloads = (item.downloads || 0) + 1
    }
  }
}
</script>

<style scoped>
.sw-hero { background: linear-gradient(120deg, #0f172a, #0e7490); color: #fff; padding: 40px 16px; text-align: center; }
.sw-hero h1 { margin: 0 0 8px; }
.sw-hero p { margin: 0 0 16px; opacity: .85; }
.sw-search { width: min(420px, 90%); }
.sw-body { max-width: 1200px; margin: auto; padding: 24px 16px; }
.sw-cats { margin-bottom: 18px; display: flex; gap: 8px; flex-wrap: wrap; }
.sw-card { margin-bottom: 18px; border-radius: 12px; }
.sw-top { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.sw-top > div { min-width: 0; flex: 1; }
.sw-top .el-button { flex-shrink: 0; }
.sw-name { margin: 0 0 6px; font-size: 17px; word-break: break-word; }
.sw-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.sw-tags >>> .el-tag { max-width: 100%; overflow: hidden; text-overflow: ellipsis; }
.sw-desc { color: #4b5563; font-size: 14px; margin: 12px 0; min-height: 40px; white-space: pre-wrap; }
.sw-meta { display: flex; justify-content: space-between; font-size: 12px; color: #9ca3af; border-top: 1px solid #f1f5f9; padding-top: 8px; }
</style>
