<template>
  <el-dialog
    :title="announcement ? announcement.title : '系统公告'"
    :visible.sync="visible"
    width="min(640px, 92vw)"
    :close-on-click-modal="false"
    append-to-body
    class="login-notice-dialog"
  >
    <div v-if="announcement" class="notice-body">
      <div class="notice-meta" v-if="announcement.gmtModified || announcement.gmtCreate">
        发布时间：{{ announcement.gmtModified || announcement.gmtCreate }}
      </div>
      <Markdown :content="announcement.content || ''" />
    </div>
    <span slot="footer" class="notice-footer">
      <el-checkbox v-model="dontShowAgain">不再提示本条公告</el-checkbox>
      <el-button type="primary" size="small" @click="close">我知道了</el-button>
    </span>
  </el-dialog>
</template>

<script>
import { mapGetters } from 'vuex'
import api from '@/common/api'
import Markdown from '@/components/oj/common/Markdown.vue'

const STORAGE_KEY = 'hoj_login_notice_dismissed'

export default {
  name: 'LoginAnnouncementModal',
  components: { Markdown },
  data() {
    return {
      visible: false,
      announcement: null,
      dontShowAgain: false,
      shownInSession: false
    }
  },
  computed: {
    ...mapGetters(['isAuthenticated'])
  },
  watch: {
    isAuthenticated(newVal, oldVal) {
      if (newVal && !oldVal) {
        this.shownInSession = false
        this.checkAndShow()
      }
    }
  },
  mounted() {
    if (this.isAuthenticated) {
      this.checkAndShow()
    }
  },
  methods: {
    noticeKey(a) {
      return `${a.id}_${a.gmtModified || a.gmtCreate || ''}`
    },
    checkAndShow() {
      if (this.shownInSession) return
      api.getCommonAnnouncement(1, 1).then(res => {
        const records = (res.data && res.data.data && res.data.data.records) || []
        if (!records.length) return
        const latest = records[0]
        const key = this.noticeKey(latest)
        if (localStorage.getItem(STORAGE_KEY) === key) return
        if (sessionStorage.getItem(STORAGE_KEY) === key) return
        this.announcement = latest
        this.dontShowAgain = false
        this.visible = true
        this.shownInSession = true
      }).catch(() => {})
    },
    close() {
      if (this.announcement) {
        const key = this.noticeKey(this.announcement)
        sessionStorage.setItem(STORAGE_KEY, key)
        if (this.dontShowAgain) {
          localStorage.setItem(STORAGE_KEY, key)
        }
      }
      this.visible = false
    }
  }
}
</script>

<style scoped>
.notice-body { max-height: 60vh; overflow-y: auto; line-height: 1.6; }
.notice-meta { font-size: 12px; color: #909399; margin-bottom: 10px; }
.notice-footer { display: flex; justify-content: space-between; align-items: center; }
</style>
