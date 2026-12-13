<template>
  <div class="pptx-wrap" v-loading="loading">
    <div v-if="error" class="pptx-err">{{ error }}</div>
    <div ref="container" class="pptx-box"></div>
  </div>
</template>

<script>
import { init } from 'pptx-preview'

export default {
  name: 'PptxViewer',
  props: {
    url: { type: String, required: true }
  },
  data() {
    return { loading: false, error: '', previewer: null }
  },
  watch: {
    url() { this.render() }
  },
  mounted() {
    this.render()
  },
  beforeDestroy() {
    if (this.previewer && this.previewer.destroy) this.previewer.destroy()
  },
  methods: {
    async render() {
      if (!this.url || !this.$refs.container) return
      this.loading = true
      this.error = ''
      try {
        const res = await fetch(this.url)
        if (!res.ok) throw new Error('HTTP ' + res.status)
        const buf = await res.arrayBuffer()
        this.$refs.container.innerHTML = ''
        const width = Math.max(320, this.$refs.container.clientWidth || 720)
        const height = Math.round(width * 9 / 16) + 60
        this.previewer = init(this.$refs.container, { width, height })
        await this.previewer.preview(buf)
      } catch (e) {
        this.error = 'PPTX 加载失败（仅支持 .pptx 格式，旧版 .ppt 请点击下载查看）：' + (e.message || e)
      } finally {
        this.loading = false
      }
    }
  }
}
</script>

<style scoped>
.pptx-wrap { width: 100%; min-height: 200px; }
.pptx-box { width: 100%; overflow: auto; }
.pptx-err { color: #ef4444; font-size: 13px; padding: 12px 0; }
</style>
