<template>
  <div class="mx-admin">
    <el-card>
      <div slot="header" class="head">
        <span>{{ isAdminRole ? '视频课程管理' : '我的视频课程' }}</span>
        <el-button size="small" @click="$router.push('/mx-course')">返回课程列表</el-button>
        <el-button type="primary" size="small" @click="edit({})">新建课程</el-button>
      </div>
      <el-table :data="list" v-loading="loading" border>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="teacher" label="讲师" width="110" />
        <el-table-column label="价格" width="80"><template slot-scope="s">{{ s.row.price || '免费' }}</template></el-table-column>
        <el-table-column label="权限方式" width="110">
          <template slot-scope="s">{{ s.row.accessType === 'FREE' ? '登录即可加入' : '仅分配/购买' }}</template>
        </el-table-column>
        <el-table-column label="审核状态" width="120">
          <template slot-scope="s">
            <el-tag size="small" :type="reviewTag(s.row.reviewStatus)">{{ reviewLabel(s.row.reviewStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="上架" width="80">
          <template slot-scope="s">
            <el-switch :value="s.row.status" :disabled="!s.row.status && !canPublish(s.row)"
              @change="online => setStatus(s.row, online)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="390">
          <template slot-scope="s">
            <el-button size="mini" @click="$router.push('/mx-course/' + s.row.id)">预览</el-button>
            <el-button size="mini" @click="edit(s.row)">编辑</el-button>
            <el-button size="mini" @click="openOutline(s.row)">大纲</el-button>
            <el-button size="mini" type="success" @click="openMembers(s.row)">学员/分配</el-button>
            <el-button size="mini" type="warning" plain @click="openRedeem(s.row)">兑换码</el-button>
            <el-button v-if="isOwnerOrAdmin(s.row)" size="mini" type="primary" plain @click="openCollabs(s.row)">协作</el-button>
            <el-button v-if="isOwnerOrAdmin(s.row)" size="mini" type="danger" @click="remove(s.row)">删除</el-button>
            <template v-if="isSuperAdmin && s.row.reviewStatus === 'PENDING'">
              <el-button size="mini" type="success" @click="review(s.row, true)">审核通过</el-button>
              <el-button size="mini" type="warning" @click="review(s.row, false)">驳回</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog :title="form.id ? '编辑课程' : '新建课程'" :visible.sync="formVisible" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="讲师"><el-input v-model="form.teacher" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.level" clearable><el-option v-for="l in ['入门','基础','提高','进阶']" :key="l" :label="l" :value="l" /></el-select>
        </el-form-item>
        <el-form-item label="课程封面">
          <div v-if="!form.cover" class="cover-uploader">
            <el-upload drag :action="uploadUrl" :headers="uploadHeaders" :data="{ kind: 'file' }" accept="image/png,image/jpeg,image/gif"
              :show-file-list="false" :before-upload="beforeCover" :on-success="onCoverOk" :on-error="() => $message.error('封面上传失败')">
              <i class="el-icon-picture-outline"></i>
              <div class="el-upload__text">拖拽封面图到此处，或<em>点击上传</em></div>
              <div class="el-upload__tip" slot="tip">建议 16:9 比例，支持 jpg / png / gif，不超过 10MB</div>
            </el-upload>
            <el-button type="text" size="mini" @click="showCoverLink = !showCoverLink">或输入封面图片链接</el-button>
            <el-input v-if="showCoverLink" v-model="form.cover" placeholder="https://..." size="small" />
          </div>
          <div v-else class="cover-card">
            <img :src="form.cover" class="cover-preview" />
            <div class="cover-actions">
              <el-upload :action="uploadUrl" :headers="uploadHeaders" :data="{ kind: 'file' }" accept="image/png,image/jpeg,image/gif"
                :show-file-list="false" :before-upload="beforeCover" :on-success="onCoverOk" :on-error="() => $message.error('封面上传失败')">
                <el-button size="mini" type="primary" plain>更换封面</el-button>
              </el-upload>
              <el-button size="mini" type="danger" plain @click="$set(form, 'cover', '')">移除</el-button>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="价格(元)"><el-input-number v-model="form.price" :min="0" /></el-form-item>
        <el-form-item label="权限方式">
          <el-radio-group v-model="form.accessType">
            <el-radio label="FREE">登录即可加入(需价格为0)</el-radio>
            <el-radio label="ASSIGN">仅管理员分配/购买</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.rank" /></el-form-item>
        <el-form-item v-if="!isAdminRole || (form.id && form.reviewStatus !== 'NOT_REQUIRED')" label="审核">
          <el-alert title="保存课程内容后将下架并进入待审核；超级管理员审核通过后才能上架。" type="warning" :closable="false" />
        </el-form-item>
        <el-form-item label="介绍"><el-input type="textarea" :rows="4" v-model="form.description" /></el-form-item>
      </el-form>
      <span slot="footer"><el-button type="primary" @click="save(form, true)">保存</el-button></span>
    </el-dialog>

    <el-dialog :title="'大纲 - ' + (cur && cur.title)" :visible.sync="outlineVisible" width="900px" top="4vh">
      <el-alert v-if="!isAdminRole || (cur && cur.reviewStatus !== 'NOT_REQUIRED')"
        title="保存大纲后课程将下架并重新待审核。" type="warning" :closable="false" />
      <div v-for="(s, si) in sections" :key="si" class="sec">
        <div class="row">
          <el-input v-model="s.title" placeholder="章节标题" size="small" />
          <el-button size="mini" @click="move(sections, si, -1)">↑</el-button>
          <el-button size="mini" @click="move(sections, si, 1)">↓</el-button>
          <el-button size="mini" type="danger" @click="sections.splice(si, 1)">删章</el-button>
        </div>
        <div v-for="(l, li) in s.lessons" :key="li" class="lesson">
          <div class="row">
            <el-input v-model="l.title" placeholder="课时标题" size="small" />
            <el-select v-model="l.tid" filterable remote clearable size="small" style="width:260px"
              placeholder="选择已有题单(可搜索)" :remote-method="searchTrainings" @visible-change="v => v && searchTrainings('')">
              <el-option v-for="t in trainings" :key="t.id" :label="`#${t.id} ${t.title}`" :value="String(t.id)" />
              <el-option v-if="l.tid && !trainings.some(t => String(t.id) === l.tid)" :label="'#' + l.tid" :value="l.tid" />
            </el-select>
            <el-button v-if="isAdminRole" size="mini" type="primary" plain @click="newTraining(l)">新建题单</el-button>
            <el-button v-if="isAdminRole" size="mini" :disabled="!l.tid" @click="manageProblems(l)">管理题目</el-button>
            <el-checkbox v-model="l.freePreview">试看</el-checkbox>
            <el-checkbox v-model="l.isLive">直播课时</el-checkbox>
            <el-button size="mini" @click="move(s.lessons, li, -1)">↑</el-button>
            <el-button size="mini" @click="move(s.lessons, li, 1)">↓</el-button>
            <el-button size="mini" type="danger" @click="s.lessons.splice(li, 1)">删</el-button>
          </div>
          <!-- 直播课时配置 -->
          <div v-if="l.isLive" class="live-box">
            <div class="row" style="flex-wrap:wrap">
              <el-tag type="danger" size="small" effect="dark">直播配置</el-tag>
              <el-select v-model="l.liveStatus" size="small" style="width:120px" placeholder="直播状态">
                <el-option :value="0" label="未开始" />
                <el-option :value="1" label="直播中" />
                <el-option :value="2" label="已结束" />
              </el-select>
              <el-date-picker v-model="l.liveStartTime" type="datetime" value-format="yyyy-MM-dd HH:mm:ss" placeholder="预计开播时间" size="small" style="width:200px" />
              <el-input v-model="l.liveStreamKey" size="small" style="width:200px" placeholder="推流码(留空保存自动生成)" />
              <el-button size="mini" type="danger" icon="el-icon-video-camera" @click="openWebLive(l)">网页开播</el-button>
              <el-button size="mini" plain @click="copyText('rtmp://akioi.top:1935/live')">复制推流服务器</el-button>
              <el-button size="mini" plain :disabled="!l.liveStreamKey" @click="copyText(l.liveStreamKey)">复制推流码</el-button>
            </div>
            <div class="live-tip">
              点击「网页开播」可直接在浏览器开启摄像头 / 麦克风 / 屏幕共享推流（无需 OBS）；也兼容 OBS 推流（<code>rtmp://akioi.top:1935/live</code>，串流密钥 <code>{{ l.liveStreamKey || '保存自动生成' }}</code>）。
            </div>
            <el-input v-model="l.liveUrl" size="mini" placeholder="可选：外部直播流地址(.m3u8)，留空则自动使用自建 SRS 直播流" style="margin-top:6px" />
          </div>
          <!-- 视频:点击/拖拽上传 -->
          <div v-if="!l.videoUrl" class="uploader">
            <el-upload drag :action="uploadUrl" :headers="uploadHeaders" :data="{ kind: 'video' }" accept="video/*"
              :show-file-list="false" :before-upload="f => beforeVideo(f, l)"
              :on-progress="(e) => onProgress(e, l)" :on-success="(r) => onVideoOk(r, l)" :on-error="() => onFail(l)">
              <i class="el-icon-upload"></i>
              <div class="el-upload__text">将视频拖到此处,或<em>点击上传</em></div>
              <div class="el-upload__tip" slot="tip">支持 mp4 / webm / mov,单文件最大 512MB</div>
            </el-upload>
            <el-progress v-if="l._pct > 0 && l._pct < 100" :percentage="l._pct" style="margin-top:6px" />
            <el-button type="text" size="mini" @click="$set(l, '_showLink', !l._showLink)">或使用外部视频链接</el-button>
            <el-input v-if="l._showLink" v-model="l.videoUrl" placeholder="https://..." size="small" />
          </div>
          <div v-else class="video-card">
            <video :src="l.videoUrl" controls preload="metadata"></video>
            <div class="video-meta">
              <div class="vname" :title="l.videoUrl">{{ l._videoName || l.videoUrl }}</div>
              <el-upload :action="uploadUrl" :headers="uploadHeaders" :data="{ kind: 'video' }" accept="video/*"
                :show-file-list="false" :before-upload="f => beforeVideo(f, l)"
                :on-progress="(e) => onProgress(e, l)" :on-success="(r) => onVideoOk(r, l)" :on-error="() => onFail(l)">
                <el-button size="mini" type="primary" plain>更换视频</el-button>
              </el-upload>
              <el-button size="mini" type="danger" plain @click="l.videoUrl = ''; l._videoName = ''">移除</el-button>
              <el-progress v-if="l._pct > 0 && l._pct < 100" :percentage="l._pct" />
            </div>
          </div>
          <el-input type="textarea" :rows="2" v-model="l.content" placeholder="课时内容" />
          <!-- 学习资源:多文件上传,可改名/删除 -->
          <div class="res-box">
            <div v-for="(r, ri) in l._res" :key="ri" class="res-item">
              <i class="el-icon-document"></i>
              <el-input v-model="r.name" size="mini" />
              <span class="rsize">{{ fmtSize(r.size) }}</span>
              <el-button size="mini" type="text" @click="window_open(r.url)">预览</el-button>
              <el-button size="mini" type="text" style="color:#f56c6c" @click="l._res.splice(ri, 1)">删除</el-button>
            </div>
            <el-upload multiple drag :action="uploadUrl" :headers="uploadHeaders" :data="{ kind: 'file' }"
              :show-file-list="false" :on-success="(r) => onResOk(r, l)" :on-error="() => onFail(l)">
              <i class="el-icon-folder-add"></i>
              <div class="el-upload__text">课件 / 资料:拖拽或<em>点击上传</em>(可多选)</div>
            </el-upload>
          </div>
        </div>
        <el-button size="mini" @click="s.lessons.push(newLesson())">+ 课时</el-button>
      </div>
      <el-button size="small" @click="sections.push({ title: '', lessons: [] })">+ 章节</el-button>
      <span slot="footer"><el-button type="primary" @click="saveOutline(false)">保存大纲</el-button></span>
    </el-dialog>

    <el-dialog :title="'学员 - ' + (cur && cur.title)" :visible.sync="memberVisible" width="780px">
      <div class="row" style="flex-wrap:wrap;margin-bottom:10px">
        <el-select v-model="groupAssign.gid" filterable remote clearable size="small" style="width:260px"
          placeholder="选择团队赋予整队权限(可搜索)" :remote-method="searchGroups" @visible-change="v => v && searchGroups('')">
          <el-option v-for="g in groupOptions" :key="g.id" :label="`#${g.id} ${g.name}`" :value="g.id" />
        </el-select>
        <el-date-picker v-model="groupAssign.expire" type="datetime" value-format="yyyy-MM-dd HH:mm:ss" placeholder="团队有效期(留空=永久)" size="small" />
        <el-button type="success" size="small" @click="doAssignGroup">赋予团队权限</el-button>
      </div>
      <el-table v-if="courseGroups.length" :data="courseGroups" border size="small" style="margin-bottom:14px">
        <el-table-column prop="groupName" label="已授权团队" />
        <el-table-column prop="expireTime" label="到期" width="170"><template slot-scope="s"><span v-if="s.row.expireTime">{{ s.row.expireTime | localtime }}</span><span v-else>永久</span></template></el-table-column>
        <el-table-column prop="assignedBy" label="分配人" width="100" />
        <el-table-column label="操作" width="80">
          <template slot-scope="s"><el-button size="mini" type="danger" @click="revokeGroup(s.row)">移除</el-button></template>
        </el-table-column>
      </el-table>
      <div class="assign">
        <el-input type="textarea" :rows="3" v-model="assign.names" placeholder="输入用户名,每行一个或用逗号分隔" />
        <el-date-picker v-model="assign.expire" type="datetime" value-format="yyyy-MM-dd HH:mm:ss" placeholder="有效期(留空=永久)" size="small" />
        <el-button type="primary" size="small" @click="doAssign">分配课程</el-button>
      </div>
      <el-table :data="members" border size="small" style="margin-top:12px">
        <el-table-column prop="username" label="用户名" />
        <el-table-column prop="nickname" label="昵称" />
        <el-table-column prop="source" label="来源" width="90" />
        <el-table-column prop="expireTime" label="到期" width="170"><template slot-scope="s"><span v-if="s.row.expireTime">{{ s.row.expireTime | localtime }}</span><span v-else>永久</span></template></el-table-column>
        <el-table-column prop="assignedBy" label="分配人" width="100" />
        <el-table-column label="操作" width="80">
          <template slot-scope="s"><el-button size="mini" type="danger" @click="revoke(s.row)">回收</el-button></template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog :title="'协作管理员(仅修改权限，无删除权限) - ' + (cur && cur.title)" :visible.sync="collabVisible" width="680px">
      <div class="assign">
        <el-input type="textarea" :rows="2" v-model="collabNames" placeholder="输入视频课程管理员用户名，每行一个或用逗号分隔" />
        <el-button type="primary" size="small" @click="doShare">分享课程</el-button>
      </div>
      <el-table :data="collabs" border size="small" style="margin-top:12px">
        <el-table-column prop="username" label="用户名" />
        <el-table-column prop="nickname" label="昵称" />
        <el-table-column prop="grantedBy" label="分享人" width="110" />
        <el-table-column label="操作" width="80">
          <template slot-scope="s"><el-button size="mini" type="danger" @click="unshare(s.row)">移除</el-button></template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog :title="'课程兑换码 - ' + (cur && cur.title)" :visible.sync="redeemVisible" width="820px">
      <div class="row" style="flex-wrap:wrap;margin-bottom:12px">
        <span>生成数量</span><el-input-number v-model="redeemForm.count" :min="1" :max="200" size="small" style="width:110px" />
        <span>每码可用次数</span><el-input-number v-model="redeemForm.maxUses" :min="1" :max="10000" size="small" style="width:110px" />
        <span>有效天数(0=永久)</span><el-input-number v-model="redeemForm.expireDays" :min="0" :max="3650" size="small" style="width:110px" />
        <el-button type="primary" size="small" @click="genRedeem">生成兑换码</el-button>
        <el-button size="small" @click="copyAllRedeem" :disabled="!redeemList.length">复制全部可用</el-button>
      </div>
      <el-table :data="redeemList" border size="small" max-height="380">
        <el-table-column prop="code" label="兑换码" min-width="160">
          <template slot-scope="s">
            <code style="font-weight:700">{{ s.row.code }}</code>
            <el-button type="text" size="mini" style="margin-left:6px" @click="copyText(s.row.code)">复制</el-button>
          </template>
        </el-table-column>
        <el-table-column label="已用/上限" width="100">
          <template slot-scope="s">{{ s.row.usedCount }} / {{ s.row.maxUses }}</template>
        </el-table-column>
        <el-table-column label="兑换有效期" width="100">
          <template slot-scope="s">{{ s.row.expireDays ? s.row.expireDays + ' 天' : '永久' }}</template>
        </el-table-column>
        <el-table-column prop="createdBy" label="创建人" width="100" />
        <el-table-column label="操作" width="80">
          <template slot-scope="s"><el-button size="mini" type="danger" @click="delRedeem(s.row)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <WebLiveStudio :visible.sync="studioVisible" :stream-key="studioLesson ? studioLesson.liveStreamKey : ''"
      :lesson-title="studioLesson ? studioLesson.title : ''"
      @live-started="onLiveStatusAuto(1)" @live-stopped="onLiveStatusAuto(2)" />
  </div>
</template>

<script>
import api from '@/common/api'
import WebLiveStudio from './WebLiveStudio.vue'
export default {
  name: 'AdminCourse',
  components: { WebLiveStudio },
  data() {
    return {
      list: [], loading: false, cur: null,
      form: {}, formVisible: false, showCoverLink: false,
      sections: [], outlineVisible: false,
      members: [], memberVisible: false, assign: { names: '', expire: '' },
      courseGroups: [], groupOptions: [], groupAssign: { gid: null, expire: '' },
      collabs: [], collabVisible: false, collabNames: '',
      redeemList: [], redeemVisible: false, redeemForm: { count: 1, maxUses: 1, expireDays: 0 },
      studioVisible: false, studioLesson: null,
      trainings: []
    }
  },
  computed: {
    isAdminRole() { return this.$store.getters.isAdminRole },
    isSuperAdmin() { return this.$store.getters.isSuperAdmin },
    uploadUrl() { return '/api/admin/course/upload' },
    uploadHeaders() { return { Authorization: localStorage.getItem('token') || '', 'Url-Type': 'admin' } }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.admin_getCourseList().then(res => { this.list = res.data.data || []; this.loading = false }, () => { this.loading = false })
    },
    reviewLabel(status) {
      return ({ NOT_REQUIRED: '无需审核', PENDING: '待审核', APPROVED: '审核通过', REJECTED: '已驳回' })[status] || '待审核'
    },
    reviewTag(status) {
      return ({ NOT_REQUIRED: 'info', PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' })[status] || 'warning'
    },
    canPublish(row) {
      return row.reviewStatus === 'APPROVED' || (this.isAdminRole && row.reviewStatus === 'NOT_REQUIRED')
    },
    isOwnerOrAdmin(row) {
      const uid = this.$store.getters.userInfo && this.$store.getters.userInfo.uid
      return this.isAdminRole || (row && row.ownerUid && uid && row.ownerUid === uid)
    },
    openCollabs(row) {
      this.cur = row; this.collabNames = ''
      this.loadCollabs(); this.collabVisible = true
    },
    loadCollabs() { api.admin_getCourseCollaborators(this.cur.id).then(res => { this.collabs = res.data.data || [] }) },
    doShare() {
      const names = this.collabNames.split(/[\s,，;；]+/).filter(Boolean)
      api.admin_shareCourse({ cid: this.cur.id, usernames: names }).then(res => {
        const d = res.data.data || {}
        this.$message.success(`已分享给 ${(d.shared || []).length} 人`)
        if ((d.notFound || []).length) this.$message.warning('未找到用户: ' + d.notFound.join(', '))
        if ((d.notCourseAdmin || []).length) this.$message.warning('非视频课程管理员: ' + d.notCourseAdmin.join(', '))
        this.collabNames = ''; this.loadCollabs()
      })
    },
    unshare(m) {
      api.admin_unshareCourse(this.cur.id, m.uid).then(() => { this.$message.success('已移除'); this.loadCollabs() })
    },
    openRedeem(row) {
      this.cur = row
      this.redeemForm = { count: 1, maxUses: 1, expireDays: 0 }
      this.loadRedeem(); this.redeemVisible = true
    },
    loadRedeem() { api.admin_getCourseRedeemCodes(this.cur.id).then(res => { this.redeemList = res.data.data || [] }) },
    genRedeem() {
      api.admin_generateCourseRedeemCodes({
        cid: this.cur.id,
        count: this.redeemForm.count,
        maxUses: this.redeemForm.maxUses,
        expireDays: this.redeemForm.expireDays > 0 ? this.redeemForm.expireDays : null
      }).then(res => {
        const created = res.data.data || []
        this.$message.success(`已生成 ${created.length} 个兑换码`)
        this.loadRedeem()
      })
    },
    delRedeem(r) {
      api.admin_deleteCourseRedeemCode(r.id).then(() => { this.$message.success('已删除'); this.loadRedeem() })
    },
    copyText(text) {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(() => this.$message.success('已复制'))
      } else {
        this.$message.info(text)
      }
    },
    copyAllRedeem() {
      const avail = this.redeemList.filter(r => r.usedCount < r.maxUses).map(r => r.code).join('\n')
      if (!avail) return this.$message.warning('没有可用兑换码')
      this.copyText(avail)
    },
    setStatus(row, online) {
      api.admin_setCourseStatus(row.id, online).then(() => {
        this.$message.success(online ? '已上架' : '已下架')
        this.load()
      }, this.load)
    },
    review(row, approve) {
      this.$confirm(approve ? '确认已查看该课程内容并审核通过？审核通过后仍须上架。' : '确认驳回该课程？修改内容后可重新审核。', '课程审核', { type: 'warning' })
        .then(() => api.admin_reviewCourse(row.id, row.reviewVersion, approve))
        .then(() => { this.$message.success(approve ? '审核通过' : '已驳回'); this.load() })
        .catch(() => this.load())
    },
    edit(row) {
      this.form = Object.assign({ price: 0, accessType: 'FREE', status: false, rank: 0, cover: '' }, row)
      this.showCoverLink = false
      this.formVisible = true
    },
    beforeCover(f) {
      if (!/\.(png|jpg|jpeg|gif)$/i.test(f.name) && !/^image\/(png|jpeg|gif)$/.test(f.type)) {
        this.$message.error('请选择 jpg / png / gif 图片')
        return false
      }
      if (f.size > 10 * 1024 * 1024) {
        this.$message.error('封面图片不能超过 10MB')
        return false
      }
      return true
    },
    onCoverOk(r) {
      if (r && r.status === 200) {
        this.$set(this.form, 'cover', r.data.url)
        this.$message.success('封面上传成功')
      } else {
        this.$message.error((r && r.msg) || '封面上传失败')
      }
    },
    save(row, close) {
      if (document.activeElement && document.activeElement.blur) document.activeElement.blur()
      this.$nextTick(() => {
        row.price = Number(row.price) || 0
        if (row.accessType === 'FREE' && row.price > 0) return this.$message.error('收费课程请选择"仅管理员分配/购买"')
        api.admin_saveCourse(row).then(() => {
          this.$message.success('已保存')
          if (close) this.formVisible = false
          this.load()
        }, this.load)
      })
    },
    remove(row) {
      this.$confirm('确定删除该课程及其全部大纲/学员/进度?', '提示', { type: 'warning' })
        .then(() => api.admin_deleteCourse(row.id)).then(this.load).catch(() => {})
    },
    searchTrainings(q) {
      api.admin_listCourseTrainings(q).then(res => { this.trainings = res.data.data || [] })
    },
    newTraining(l) {
      this.$prompt('题单标题', '新建题单', { inputValue: l.title || '' }).then(({ value }) => {
        return api.admin_createCourseTraining({ title: value })
      }).then(res => {
        const t = res.data.data
        this.trainings.unshift(t)
        this.$set(l, 'tid', String(t.id))
        this.$message.success('已创建题单 #' + t.id + ',点击"管理题目"添加题目')
      }).catch(() => {})
    },
    manageProblems(l) {
      const r = this.$router.resolve({ name: 'admin-training-problem-list', params: { trainingId: l.tid } })
      window.open(r.href, '_blank')
    },
    newLesson() { return { title: '', videoUrl: '', content: '', resources: '', _res: [], tid: '', freePreview: false, isLive: false, liveStatus: 0, liveStartTime: '', liveStreamKey: '', liveUrl: '' } },
    window_open(url) { window.open(url, '_blank') },
    fmtSize(n) {
      n = Number(n) || 0
      if (n > 1048576) return (n / 1048576).toFixed(1) + ' MB'
      if (n > 1024) return (n / 1024).toFixed(0) + ' KB'
      return n ? n + ' B' : ''
    },
    beforeVideo(f, l) {
      if (!/^video\//.test(f.type) && !/\.(mp4|webm|mov|m4v)$/i.test(f.name)) { this.$message.error('请选择 mp4/webm/mov 视频'); return false }
      if (f.size > 512 * 1024 * 1024) { this.$message.error('视频不能超过 512MB'); return false }
      this.$set(l, '_pct', 1)
      return true
    },
    onProgress(e, l) { this.$set(l, '_pct', Math.floor(e.percent || 0)) },
    onVideoOk(r, l) {
      this.$set(l, '_pct', 0)
      if (r && r.status === 200) {
        l.videoUrl = r.data.url; this.$set(l, '_videoName', r.data.name)
        this.$message.success('视频上传成功')
      } else this.$message.error((r && r.msg) || '上传失败')
    },
    onResOk(r, l) {
      if (r && r.status === 200) {
        if (!l._res) this.$set(l, '_res', [])
        l._res.push({ name: r.data.name, url: r.data.url, size: r.data.size })
      } else this.$message.error((r && r.msg) || '上传失败')
    },
    onFail(l) { this.$set(l, '_pct', 0); this.$message.error('上传失败,请检查网络或登录状态') },
    move(arr, i, d) {
      const j = i + d
      if (j < 0 || j >= arr.length) return
      arr.splice(j, 0, arr.splice(i, 1)[0])
    },
    openOutline(row) {
      this.cur = row
      api.admin_getCourseOutline(row.id).then(res => {
        const d = res.data.data
        this.sections = d.sections.map(s => ({
          id: s.id, title: s.title,
          lessons: d.lessons.filter(l => l.sid === s.id).map(l => Object.assign({}, l, {
            tid: l.tid == null ? '' : String(l.tid),
            isLive: !!l.isLive,
            liveStatus: l.liveStatus == null ? 0 : l.liveStatus,
            liveStartTime: l.liveStartTime ? this.$options.filters.localtime(l.liveStartTime) : '',
            liveStreamKey: l.liveStreamKey || '',
            liveUrl: l.liveUrl || '',
            _res: this.parseRes(l.resources)
          }))
        }))
        this.outlineVisible = true
      })
    },
    parseRes(s) {
      try { const a = JSON.parse(s || '[]'); return Array.isArray(a) ? a : [] } catch (e) { return [] }
    },
    saveOutline(silent) {
      const payload = this.sections.map(s => ({
        id: s.id, title: s.title,
        lessons: s.lessons.map(l => ({
          id: l.id, title: l.title, videoUrl: l.videoUrl, content: l.content, tid: l.tid,
          freePreview: l.freePreview,
          isLive: !!l.isLive,
          liveStatus: l.liveStatus == null ? 0 : l.liveStatus,
          liveStartTime: l.liveStartTime || null,
          liveStreamKey: l.liveStreamKey || '',
          liveUrl: l.liveUrl || '',
          resources: JSON.stringify((l._res || []).map(r => ({ name: r.name, url: r.url, size: r.size })))
        }))
      }))
      return api.admin_saveCourseOutline(this.cur.id, payload).then(() => {
        if (silent !== true) {
          this.$message.success('大纲已保存'); this.outlineVisible = false; this.load()
        }
      })
    },
    openWebLive(l) {
      if (!l.liveStreamKey) {
        this.$set(l, 'liveStreamKey', 'c' + this.cur.id + '_' + Math.random().toString(36).slice(2, 10))
      }
      this.studioLesson = l
      this.saveOutline(true).then(() => {
        this.studioVisible = true
      })
    },
    onLiveStatusAuto(st) {
      if (!this.studioLesson) return
      this.$set(this.studioLesson, 'liveStatus', st)
      this.saveOutline(true)
    },
    openMembers(row) {
      this.cur = row; this.assign = { names: '', expire: '' }; this.groupAssign = { gid: null, expire: '' }
      this.loadMembers(); this.loadCourseGroups(); this.memberVisible = true
    },
    loadMembers() { api.admin_getCourseMembers(this.cur.id).then(res => { this.members = res.data.data || [] }) },
    loadCourseGroups() { api.admin_getCourseGroups(this.cur.id).then(res => { this.courseGroups = res.data.data || [] }) },
    searchGroups(q) { api.admin_searchCourseGroups(q).then(res => { this.groupOptions = res.data.data || [] }) },
    doAssignGroup() {
      if (!this.groupAssign.gid) return this.$message.warning('请先选择一个团队')
      api.admin_assignCourseGroup({ cid: this.cur.id, gid: this.groupAssign.gid, expireTime: this.groupAssign.expire || null }).then(() => {
        this.$message.success('已赋予该团队全部成员课程权限')
        this.groupAssign = { gid: null, expire: '' }
        this.loadCourseGroups()
      })
    },
    revokeGroup(g) {
      api.admin_revokeCourseGroup(this.cur.id, g.gid).then(() => { this.$message.success('已移除团队权限'); this.loadCourseGroups() })
    },
    doAssign() {
      const names = this.assign.names.split(/[\s,，;；]+/).filter(Boolean)
      api.admin_assignCourse({ cid: this.cur.id, usernames: names, expireTime: this.assign.expire || null }).then(res => {
        const d = res.data.data || {}
        this.$message.success(`已分配 ${(d.assigned || []).length} 人`)
        if ((d.notFound || []).length) this.$message.warning('未找到用户: ' + d.notFound.join(', '))
        this.assign.names = ''; this.loadMembers()
      })
    },
    revoke(m) {
      api.admin_revokeCourse(this.cur.id, m.uid).then(() => { this.$message.success('已回收'); this.loadMembers() })
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
.sec { border: 1px solid #e5e7eb; border-radius: 8px; padding: 10px; margin-bottom: 12px; }
.lesson { background: #f8fafc; border-radius: 6px; padding: 8px; margin: 8px 0; display: grid; gap: 6px; }
.row { display: flex; gap: 8px; align-items: center; }
.assign { display: grid; gap: 8px; }
.uploader >>> .el-upload, .uploader >>> .el-upload-dragger { width: 100%; }
.uploader >>> .el-upload-dragger { height: 110px; padding-top: 10px; transition: all .2s; }
.uploader >>> .el-upload-dragger:hover { background: #f0f9ff; }
.uploader >>> .el-icon-upload { font-size: 40px; margin: 0; color: #409eff; }
.video-card { display: flex; gap: 12px; background: #fff; border: 1px solid #e5e7eb; border-radius: 8px; padding: 8px; }
.video-card video { width: 220px; aspect-ratio: 16/9; background: #111827; border-radius: 6px; }
.video-meta { display: flex; flex-direction: column; gap: 6px; align-items: flex-start; min-width: 0; flex: 1; }
.vname { font-size: 13px; color: #374151; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.res-box { display: grid; gap: 6px; }
.res-item { display: flex; align-items: center; gap: 8px; background: #fff; border: 1px solid #e5e7eb; border-radius: 6px; padding: 4px 8px; }
.res-item .rsize { color: #9ca3af; font-size: 12px; white-space: nowrap; }
.res-box >>> .el-upload-dragger { width: 100%; height: 70px; padding-top: 8px; }
.res-box >>> .el-upload { width: 100%; }
.res-box >>> .el-icon-folder-add { font-size: 26px; color: #409eff; }
.cover-uploader >>> .el-upload, .cover-uploader >>> .el-upload-dragger { width: 100%; }
.cover-uploader >>> .el-upload-dragger { height: 110px; padding-top: 12px; transition: all .2s; }
.cover-uploader >>> .el-upload-dragger:hover { background: #f0f9ff; }
.cover-uploader >>> .el-icon-picture-outline { font-size: 36px; color: #409eff; }
.cover-card { display: flex; gap: 12px; align-items: flex-start; }
.cover-preview { width: 220px; aspect-ratio: 16/9; object-fit: cover; border-radius: 8px; border: 1px solid #e5e7eb; background: #f8fafc; }
.cover-actions { display: flex; flex-direction: column; gap: 6px; }
.live-box { background: #fef2f2; border: 1px solid #fecaca; border-radius: 8px; padding: 10px 12px; }
.live-tip { margin-top: 6px; font-size: 12px; color: #7f1d1d; line-height: 1.6; }
.live-tip code { background: #fff; padding: 1px 6px; border-radius: 4px; border: 1px solid #fecaca; font-weight: 600; }
</style>
