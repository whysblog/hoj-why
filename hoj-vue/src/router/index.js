import Vue from 'vue'
import VueRouter from 'vue-router'
import { sync } from 'vuex-router-sync'
import adminRoutes from '@/router/adminRoutes'
import ojRoutes from '@/router/ojRoutes'
import mMessage from '@/common/message'
import store from '@/store'
import NProgress from 'nprogress' // nprogress插件
import 'nprogress/nprogress.css' // nprogress样式
import i18n from '@/i18n'

// 配置NProgress进度条选项  —— 动画效果
NProgress.configure({ ease: 'ease', speed: 1000,showSpinner: false })

Vue.use(VueRouter)

//获取原型对象上的push函数
const originalPush = VueRouter.prototype.push
//修改原型对象中的push方法
VueRouter.prototype.push = function push(location) {
   return originalPush.call(this, location).catch(err => err)
}

function extractDomain(path) {
  const m = (path || '').match(/^\/d\/([a-zA-Z0-9_-]{1,32})(\/|$)/)
  return m ? m[1] : null
}

function stripDomain(path) {
  return (path || '').replace(/^\/d\/[a-zA-Z0-9_-]{1,32}(?=\/|$)/, '') || '/'
}

function cloneDomainRoutes(list, isTop) {
  const out = []
  for (const r of list) {
    if (isTop && (r.path === '*' || r.path === '/domains')) continue
    const copy = Object.assign({}, r)
    if (copy.name) copy.name = 'd_' + copy.name
    if (isTop) {
      if (copy.path === '/' || copy.path === '') {
        copy.path = '/d/:domainId'
        if (copy.redirect && typeof copy.redirect === 'string' && copy.redirect.startsWith('/')) {
          copy.redirect = to => `/d/${to.params.domainId}${r.redirect}`
        }
      } else {
        copy.path = '/d/:domainId' + (copy.path.startsWith('/') ? copy.path : '/' + copy.path)
      }
    }
    if (copy.children && copy.children.length) {
      copy.children = cloneDomainRoutes(copy.children, false)
    }
    out.push(copy)
  }
  return out
}

const baseRoutes = [...ojRoutes, ...adminRoutes]
const catchAll = baseRoutes.filter(r => r.path === '*')
const normalRoutes = baseRoutes.filter(r => r.path !== '*')
const domainRoutes = cloneDomainRoutes(normalRoutes, true)
let routes = [...normalRoutes, ...domainRoutes, ...catchAll]
const router = new VueRouter({
  mode: 'history',
  base: process.env.BASE_URL,
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    } else {
      return { x: 0, y: 0 }
    }
  },
})


// 路由判断登录 根据路由配置文件的参数(全局身份验证token)
router.beforeEach(async (to, from, next) => {
  NProgress.start()
  const toDomain = extractDomain(to.path)
  const fromDomain = extractDomain(from.path)
  if (!toDomain && fromDomain && !to.path.startsWith('/domains') && to.path !== '/real-name-auth') {
    next(`/d/${fromDomain}${to.fullPath}`)
    return
  }
  localStorage.setItem('currentDomainId', toDomain || 'system')
  const cleanPath = stripDomain(to.path)
  
  // 检查实名认证状态（对于已登录用户，除了实名认证页面本身和管理端）
  const token = localStorage.getItem('token') || ''
  if (token && to.name !== 'RealNameAuth' && to.name !== 'd_RealNameAuth' && !cleanPath.startsWith('/admin')) {
    try {
      const userInfo = store.getters.userInfo
      // 检查用户信息是否存在
      if (userInfo && userInfo.uid) {
        // 强制校验：真实姓名 + 手机号都必须完整
        const hasRealName = userInfo.realname && userInfo.realname.trim() !== ''
        const hasPhone = userInfo.phone && userInfo.phone.trim() !== ''

        // 任一缺失都强制跳转实名认证页面
        if (!hasRealName || !hasPhone) {
          console.log('用户实名信息不完整，跳转到实名认证页面', {
            hasRealName,
            hasPhone,
            realname: userInfo.realname,
            phone: userInfo.phone
          })
          next({
            path: '/real-name-auth'
          })
          return
        }
      }
    } catch (error) {
      console.error('检查实名状态失败:', error)
      // 如果检查失败，继续正常流程
    }
  }
  
  if (to.matched.some(record => record.meta.requireAuth)) { // 判断该路由是否需要登录权限
    const isSuperAdmin = store.getters.isSuperAdmin
    const isAmdin = store.getters.isAdminRole
    if (token) { // 判断当前的token是否存在 ； 登录存入的token
      // 独立视频课程管理员只能进入课程管理页，不继承其他后台路由权限。
      if (!isAmdin && store.getters.canManageCourses && cleanPath.startsWith('/admin')) {
        if (to.name === 'admin-course' || to.name === 'd_admin-course') {
          next()
        } else {
          next({ path: toDomain ? `/d/${toDomain}/admin/course` : '/admin/course' })
        }
        return
      }

      if(to.matched.some(record => record.meta.requireSuperAdmin)){ // 判断是否需要超级管理权限

        if(isSuperAdmin){ // 拥有权限就进入
          next()
        }else{ // 没有超级管理员权限 全部返回登录页，并且清除缓存
          if(to.path.split('/')[1]==='admin'){ //管理端
            next({
              path: '/admin/login' 
            })
            mMessage.error(i18n.t('m.Please_login_first_by_admin_account'))
          }else{ // oj端
            next({
              path: '/home' 
            })
            store.commit('changeModalStatus',{mode: 'Login', visible: true})
            mMessage.error(i18n.t('m.Please_login_first'))
            store.commit("clearUserInfoAndToken");
          }
        }
      }else if(to.matched.some(record => record.meta.requireAdmin)){ //判断是否需要管理员权限
        if(isAmdin || !!toDomain){
          next()
        }else{ // 没有管理员权限 全部返回登录页，并且清除缓存
          if(to.path.split('/')[1]==='admin'){ // 管理端
            next({
              path: '/admin/login' 
            })
            mMessage.error(i18n.t('m.Please_login_first_by_admin_account'))
          }else{
            next({
              path: '/home' 
            })
            store.commit('changeModalStatus',{mode: 'Login', visible: true})
            mMessage.error(i18n.t('m.Please_login_first'))
            store.commit("clearUserInfoAndToken");
          }  
        }
      }else{
        next()
      }

    } else { // 如果没有token

      if(to.path.split('/')[1]==='admin'){
        next({
          path: '/admin/login'  // 管理端无token认证返回登录页
        })
      }else{
        next({
          path: '/home'  // 无token认证的一致返回到主页
        })
        store.commit('changeModalStatus',{mode: 'Login', visible: true})
      }
      store.commit("clearUserInfoAndToken");
      mMessage.error(i18n.t('m.Please_login_first'))
    }
  } else { // 不需要登录认证的页面
    if(to.meta.access){ // 单级路由有access控制
      const webConfig = store.getters.websiteConfig;
      switch(to.meta.access){
        case 'discussion':
          if(!webConfig.openPublicDiscussion){
            next({
              path: '/home' 
            })
            mMessage.error(i18n.t('m.No_Access_There_is_no_open_discussion_area_on_the_website'))
          }
          break;
        case 'groupDiscussion':
          if(!webConfig.openGroupDiscussion){
            next({
              path: '/home' 
            })
            mMessage.error(i18n.t('m.No_Access_There_is_no_open_group_discussion_area_on_the_website'))
          }
          break;
        case 'contestComment':
          if(!webConfig.openContestComment){
            next({
              path: '/home' 
            })
            mMessage.error(i18n.t('m.No_Access_There_is_no_open_contest_comment_area_on_the_website'))
          }
          break;
      }
    }
    next()
  }
  
})

router.afterEach((to, from, next) => {
  NProgress.done()
})

sync(store, router)

export default router
