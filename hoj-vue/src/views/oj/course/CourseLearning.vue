<template>
  <div class="mx-wrap" v-loading="loading">
    <el-row :gutter="16" v-if="course">
      <el-col :xs="24" :md="5" v-show="showChapters || !isMobile">
        <el-card>
          <h4>{{ course.title }}</h4>
          <el-collapse :value="course.sections.map(s => s.id)">
            <el-collapse-item v-for="s in course.sections" :key="s.id" :name="s.id" :title="s.title">
              <div v-for="l in s.lessons" :key="l.id"
                :class="['mx-lesson', { active: l.id === lid }]">
                <a @click="go(l)">
                  {{ l.locked ? '🔒 ' : (l.done ? '✓ ' : '') }}{{ l.title }}
                  <el-tag v-if="l.isLive && l.liveStatus === 1" type="danger" size="mini" effect="dark" style="margin-left:4px">直播中</el-tag>
                  <el-tag v-else-if="l.isLive" type="warning" size="mini" style="margin-left:4px">直播</el-tag>
                </a>
              </div>
            </el-collapse-item>
          </el-collapse>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="14">
        <template v-if="lesson">
          <div v-if="lesson.isLive && lesson.liveStatus === 0" class="mx-video mx-novideo mx-live-wait">
            <div style="font-size:20px;font-weight:700;margin-bottom:8px">📡 直播尚未开始</div>
            <div v-if="lesson.liveStartTime" style="color:#d1d5db;margin-bottom:14px">
              预计开播时间：{{ lesson.liveStartTime | localtime }}
            </div>
            <el-button type="primary" size="small" icon="el-icon-refresh" @click="loadLesson">刷新直播状态</el-button>
          </div>
          <template v-else-if="videoSrc">
            <div v-if="lesson.isLive && lesson.liveStatus === 1" class="mx-live-banner">
              <span><span class="mx-live-dot"></span> 正在直播</span>
              <el-button size="mini" type="danger" plain @click="initVideo">重新连接直播流</el-button>
            </div>
            <video ref="videoEl" class="mx-video" controls :autoplay="lesson.isLive && lesson.liveStatus === 1" preload="metadata" @ended="finish"></video>
          </template>
          <div v-else class="mx-video mx-novideo">
            {{ lesson.isLive && lesson.liveStatus === 2 ? '直播已结束，回放视频准备中' : '本课时暂无视频' }}
          </div>
          <div class="mx-bar">
            <h3>
              {{ lesson.title }}
              <el-tag v-if="lesson.isLive && lesson.liveStatus === 1" type="danger" size="small" effect="dark" style="margin-left:8px">直播中</el-tag>
              <el-tag v-else-if="lesson.isLive && lesson.liveStatus === 0" type="warning" size="small" style="margin-left:8px">未开播</el-tag>
              <el-tag v-else-if="lesson.isLive && lesson.liveStatus === 2" type="info" size="small" style="margin-left:8px">直播回放</el-tag>
            </h3>
            <el-button size="small" type="primary" plain @click="finish">标记已学完</el-button>
          </div>
          <el-tabs v-model="tab">
            <el-tab-pane label="课程内容" name="a">
              <div style="white-space:pre-wrap">{{ lesson.content || '暂无内容' }}</div>
            </el-tab-pane>
            <el-tab-pane label="学习资源" name="b">
              <div v-if="!resources.length" class="mx-muted">暂无学习资源</div>
              <div v-for="(r, i) in resources" :key="i" class="mx-res-card">
                <div class="mx-res-head">
                  <div class="mx-res-info">
                    <img v-if="isPdf(r)" :src="pdfLogo" class="mx-pdf-icon" />
                    <i v-else class="el-icon-document mx-doc-icon"></i>
                    <span class="mx-res-name">{{ r.name || r.url }}</span>
                  </div>
                  <div class="mx-res-actions">
                    <el-button v-if="(isPdf(r) && isSameOrigin(r.url)) || isPpt(r)" size="mini" type="primary" plain
                      @click="togglePreview(i)">{{ previewIdx === i ? '收起预览' : '在线预览' }}</el-button>
                    <a :href="r.url" target="_blank" rel="noopener" class="mx-dl-link">下载 / 打开</a>
                  </div>
                </div>
                <div v-if="isPdf(r) && isSameOrigin(r.url) && previewIdx === i" class="mx-pdf-box">
                  <object :data="r.url" type="application/pdf" width="100%" height="720px">
                    <embed :src="r.url" type="application/pdf" width="100%" height="720px" />
                    <p class="mx-muted">当前浏览器不支持内嵌 PDF，请<a :href="r.url" target="_blank">点击下载查看</a>。</p>
                  </object>
                </div>
                <div v-if="isPpt(r) && previewIdx === i" class="mx-pdf-box">
                  <PptxViewer :url="r.url" />
                </div>
              </div>
            </el-tab-pane>
          </el-tabs>
        </template>
      </el-col>
      <el-col :xs="24" :md="5">
        <el-card class="mx-pl">
          <div class="mx-pl-head"><h4>题单</h4><span class="mx-muted">练习题目</span></div>
          <div v-if="!problems.length" class="mx-empty">暂无题单</div>
          <a v-for="p in problems" :key="p.pid" :class="['mx-prob', stCls(p)]" @click="openProblem(p)">
            <div><span class="mx-id">{{ p.problemId }}</span> {{ p.title }}</div>
            <div class="mx-meta">
              <span :class="['mx-diff', 'd' + p.difficulty]">{{ diffText(p.difficulty) }}</span>
              <span :class="['mx-st', stCls(p)]">{{ stText(p) }}</span>
            </div>
          </a>
        </el-card>
      </el-col>
    </el-row>
    <el-button class="mx-fab" type="primary" round size="small" @click="showChapters = !showChapters">章节</el-button>
  </div>
</template>

<script>
import api from '@/common/api'
import Hls from 'hls.js'
import PptxViewer from '@/components/oj/common/PptxViewer.vue'
export default {
  name: 'MxCourseLearning',
  components: { PptxViewer },
  data() {
    return {
      course: null, lesson: null, problems: [], tab: 'a', loading: false,
      showChapters: false, isMobile: window.innerWidth < 768,
      pdfLogo: require('@/assets/pdf-logo.svg'), previewIdx: null, hls: null, rtcPc: null
    }
  },
  computed: {
    cid() { return Number(this.$route.params.id) },
    lid() { return Number(this.$route.params.lessonId) },
    tid() { return this.lesson && this.lesson.tid },
    videoSrc() {
      if (!this.lesson) return ''
      if (this.lesson.isLive) {
        if (this.lesson.liveStatus === 0) return ''
        if (this.lesson.liveStatus === 1) {
          if (this.lesson.liveUrl) return this.lesson.liveUrl
          if (this.lesson.liveStreamKey) return '/live/' + this.lesson.liveStreamKey + '.m3u8'
          return ''
        }
      }
      const u = this.lesson.videoUrl
      if (!u) return ''
      const m = u.match(/^\/api\/public\/file\/([^/?#]+\.(mp4|webm|mov|m4v))$/i)
      return m ? '/api/course/video/' + m[1] : u
    },
    isHls() { return /\.m3u8(\?.*)?$/i.test(this.videoSrc || '') },
    resources() {
      try { return JSON.parse((this.lesson && this.lesson.resources) || '[]') } catch (e) { return [] }
    }
  },
  watch: {
    '$route.params.lessonId'() { this.loadLesson() },
    videoSrc() { this.$nextTick(this.initVideo) }
  },
  mounted() {
    window.addEventListener('resize', this.onResize)
    this.loadCourse().then(this.loadLesson)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.onResize)
    if (this.hls) { this.hls.destroy(); this.hls = null }
    if (this.rtcPc) { try { this.rtcPc.close() } catch (e) {} this.rtcPc = null }
  },
  methods: {
    initVideo() {
      if (this.hls) { this.hls.destroy(); this.hls = null }
      if (this.rtcPc) { try { this.rtcPc.close() } catch (e) {} this.rtcPc = null }
      const el = this.$refs.videoEl
      if (!el || !this.videoSrc) return
      el.srcObject = null
      if (this.lesson && this.lesson.isLive && this.lesson.liveStatus === 1 && !this.lesson.liveUrl && this.lesson.liveStreamKey && window.RTCPeerConnection) {
        this.startWhep(el, this.lesson.liveStreamKey)
        return
      }
      this.initStandardVideo(el)
    },
    async startWhep(el, streamKey) {
      try {
        const pc = new RTCPeerConnection({ iceServers: [] })
        this.rtcPc = pc
        pc.addTransceiver('video', { direction: 'recvonly' })
        pc.addTransceiver('audio', { direction: 'recvonly' })
        const remoteStream = new MediaStream()
        pc.ontrack = (ev) => {
          if (ev.streams && ev.streams[0]) {
            el.srcObject = ev.streams[0]
          } else {
            remoteStream.addTrack(ev.track)
            el.srcObject = remoteStream
          }
          el.play().catch(() => {})
        }
        const offer = await pc.createOffer()
        await pc.setLocalDescription(offer)
        const resp = await fetch(`/rtc/v1/whep/?app=live&stream=${encodeURIComponent(streamKey)}`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/sdp' },
          body: offer.sdp
        })
        if (!resp.ok) throw new Error('WHEP HTTP ' + resp.status)
        const answerSdp = await resp.text()
        if (this.rtcPc !== pc) return
        await pc.setRemoteDescription({ type: 'answer', sdp: answerSdp })
      } catch (e) {
        if (this.rtcPc) { try { this.rtcPc.close() } catch (err) {} this.rtcPc = null }
        this.initStandardVideo(el)
      }
    },
    initStandardVideo(el) {
      if (this.isHls) {
        el.removeAttribute('src')
        if (Hls.isSupported()) {
          this.hls = new Hls({
            maxBufferLength: 15,
            maxMaxBufferLength: 30,
            fragLoadingMaxRetry: 6,
            manifestLoadingMaxRetry: 4
          })
          this.hls.on(Hls.Events.ERROR, (_, data) => {
            if (!data.fatal || !this.hls) return
            if (data.type === Hls.ErrorTypes.NETWORK_ERROR) this.hls.startLoad()
            else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) this.hls.recoverMediaError()
          })
          this.hls.loadSource(this.videoSrc)
          this.hls.attachMedia(el)
        } else if (el.canPlayType('application/vnd.apple.mpegurl')) {
          el.src = this.videoSrc
        }
      } else {
        el.src = this.videoSrc
      }
    },
    onResize() { this.isMobile = window.innerWidth < 768 },
    loadCourse() {
      return api.getCourseDetail(this.cid).then(res => { this.course = res.data.data })
    },
    loadLesson() {
      this.loading = true
      this.lesson = null; this.problems = []; this.previewIdx = null
      api.getCourseLesson(this.lid).then(res => {
        this.lesson = res.data.data
        this.loading = false
        const idx = this.resources.findIndex(r => this.isPdf(r) && this.isSameOrigin(r.url))
        if (idx >= 0) this.previewIdx = idx
        this.$nextTick(this.initVideo)
        return api.getCourseLessonProblems(this.lid)
      }).then(res => {
        const list = res.data.data || []
        this.problems = list
        if (list.length) {
          const pidList = list.map(p => p.pid)
          api.getUserProblemStatus(pidList, false, null, null).then(sr => {
            const map = (sr.data && sr.data.data) || {}
            list.forEach(p => {
              const st = map[p.pid] ? map[p.pid].status : -10
              this.$set(p, 'myStatus', st)
            })
          }).catch(() => {})
        }
      }).catch(() => { this.loading = false })
    },
    isPdf(r) {
      return r && (/\.pdf(\?.*)?$/i.test(r.url || '') || /\.pdf$/i.test(r.name || ''))
    },
    isPpt(r) {
      return r && (/\.pptx?(\?.*)?$/i.test(r.url || '') || /\.pptx?$/i.test(r.name || ''))
    },
    pptPreviewUrl(url) {
      try {
        const full = new URL(url, window.location.origin).href
        return 'https://view.officeapps.live.com/op/embed.aspx?src=' + encodeURIComponent(full)
      } catch (e) {
        return url
      }
    },
    isSameOrigin(url) {
      try { return new URL(url, window.location.origin).origin === window.location.origin } catch (e) { return false }
    },
    togglePreview(i) { this.previewIdx = this.previewIdx === i ? null : i },
    go(l) {
      if (l.locked) return this.$message.warning('请先获得课程学习权限')
      this.$router.push(`/mx-course/${this.cid}/learning/${l.id}`)
    },
    finish() {
      api.finishCourseLesson(this.lid).then(() => { this.$message.success('已记录'); this.loadCourse() })
    },
    // 题单状态沿用 HOJ getUserProblemStatus: 0 AC / -10或空 未做 / 其余(WA/TLE/CE等) 未通过
    stCls(p) {
      if (p.myStatus === 0) return 'pass'
      if (p.myStatus === undefined || p.myStatus === null || p.myStatus === -10) return 'todo'
      return 'fail'
    },
    stText(p) {
      if (p.myStatus === 0) return '✓ 已通过'
      if (p.myStatus === undefined || p.myStatus === null || p.myStatus === -10) return '○ 未做'
      return '✗ 未通过'
    },
    diffText(d) { return ({ 0: '难度普通', 1: '难度中等', 2: '难度困难' })[d] || '未设置难度' },
    openProblem(p) {
      const route = this.tid
        ? this.$router.resolve({ path: `/course/${this.tid}/problem/${p.problemId}` })
        : this.$router.resolve({ path: `/problem/${p.problemId}` })
      window.open(route.href, '_blank')
    }
  }
}
</script>

<style scoped>
.mx-wrap { max-width: 1400px; margin: auto; padding: 24px 16px; }
.mx-video { width: 100%; aspect-ratio: 16/9; background: #111827; border-radius: 14px; display: block; }
.mx-novideo { display: flex; align-items: center; justify-content: center; color: #9ca3af; }
.mx-bar { display: flex; justify-content: space-between; align-items: center; margin-top: 12px; }
.mx-muted { color: #6b7280; font-size: 14px; }
.mx-lesson { padding: 6px 8px; border-radius: 6px; cursor: pointer; }
.mx-lesson.active { background: #e6f1fb; }
.mx-res-card { border: 1px solid #e5e7eb; border-radius: 10px; padding: 10px 14px; margin-bottom: 12px; background: #fff; }
.mx-res-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.mx-res-info { display: flex; align-items: center; gap: 8px; min-width: 0; }
.mx-pdf-icon { width: 24px; height: 24px; flex-shrink: 0; }
.mx-doc-icon { font-size: 20px; color: #409eff; }
.mx-res-name { font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mx-res-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.mx-dl-link { color: #409eff; font-size: 13px; }
.mx-pdf-box { margin-top: 10px; border-top: 1px solid #f1f5f9; padding-top: 10px; }
.mx-pl-head { display: flex; justify-content: space-between; align-items: center; }
.mx-empty { text-align: center; color: #9ca3af; padding: 20px 0; }
.mx-prob { display: block; padding: 10px; margin-top: 10px; border: 1px solid #e5e7eb; border-radius: 10px; cursor: pointer; background: #fff; }
.mx-prob.pass { background: #f0fdf4; border-color: #86efac; }
.mx-prob.fail { background: #fef2f2; border-color: #fca5a5; }
.mx-id { background: #e0f2fe; color: #0369a1; border-radius: 9999px; padding: 0 8px; font-size: 12px; }
.mx-meta { margin-top: 6px; display: flex; gap: 6px; font-size: 12px; }
.mx-diff, .mx-st { border-radius: 9999px; padding: 0 8px; background: #f3f4f6; color: #6b7280; }
.mx-diff.d0 { background: #dcfce7; color: #15803d; }
.mx-diff.d1 { background: #ffedd5; color: #c2410c; }
.mx-diff.d2 { background: #fee2e2; color: #b91c1c; }
.mx-st.pass { background: #dcfce7; color: #15803d; }
.mx-st.fail { background: #fee2e2; color: #b91c1c; }
.mx-fab { display: none; position: fixed; left: 12px; bottom: 16px; z-index: 15; }
.mx-live-wait { flex-direction: column; text-align: center; padding: 24px; }
.mx-live-banner { display: flex; justify-content: space-between; align-items: center; background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; padding: 8px 12px; border-radius: 8px; margin-bottom: 8px; font-weight: 600; font-size: 13px; }
.mx-live-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; background: #ef4444; margin-right: 6px; animation: mxPulse 1.4s infinite; }
@keyframes mxPulse { 0%, 100% { opacity: 1; } 50% { opacity: .25; } }
@media (max-width: 767px) { .mx-fab { display: inline-block; } }
</style>
