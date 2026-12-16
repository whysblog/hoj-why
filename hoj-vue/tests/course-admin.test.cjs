const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const path = require('path');
const src = path.join(__dirname, '../src');
const read = file => fs.readFileSync(path.join(src, file), 'utf8');
const constants = read('common/constants.js');
const USER_TYPE = vm.runInNewContext('(' + constants.match(/export const USER_TYPE = (\{[\s\S]*?\})/)[1] + ')');
const state = {token: 'token', userInfo: {roleList: [], uid: 'u', realname: 'Test', phone: '123'}};
const storeText = read('store/user.js');
const getterFunctions = vm.runInNewContext('(' + storeText.match(/const getters = (\{[\s\S]*?\n\})/)[1] + ')', {USER_TYPE});
const getters = {};
for (const [key, fn] of Object.entries(getterFunctions)) {
  Object.defineProperty(getters, key, {get: () => fn(state, getters)});
}
const routeText = read('router/index.js');
const guard = vm.runInNewContext('(' + routeText.slice(routeText.indexOf('router.beforeEach(') + 'router.beforeEach('.length, routeText.indexOf('\nrouter.afterEach')).trim().replace(/\)$/, '') + ')', {
  store: {getters, commit() {}}, localStorage: {getItem: () => state.token},
  NProgress: {start() {}}, mMessage: {error() {}}, i18n: {t: x => x}, console
});
async function visit(name, path, superAdmin = false) {
  const calls = [];
  await guard({name, path, matched: [{meta: {requireAuth: true, requireAdmin: true}}, {meta: {requireSuperAdmin: superAdmin}}]}, {}, x => calls.push(x));
  assert.strictEqual(calls.length, 1);
  return calls[0];
}
(async () => {
  state.userInfo.roleList = ['course_admin'];
  assert.strictEqual(getters.isCourseAdmin, true);
  assert.strictEqual(getters.canManageCourses, true);
  assert.strictEqual(getters.isAdminRole, false);
  assert.strictEqual(getters.isProblemAdmin, false);
  assert.strictEqual(await visit('admin-course', '/admin/course'), undefined);
  for (const [name, route] of [['admin-dashboard','/admin/dashboard'], ['admin-problem-list','/admin/problems'], ['admin-quiz','/admin/quiz'], ['admin-training-list','/admin/training'], ['admin-contest-list','/admin/contest'], ['admin-user','/admin/user']]) {
    assert.strictEqual((await visit(name, route, name === 'admin-user')).name, 'admin-course');
  }
  for (const role of ['root','admin','problem_admin']) {
    state.userInfo.roleList = [role];
    assert.strictEqual(getters.canManageCourses, true);
    assert.strictEqual(await visit('admin-course','/admin/course'), undefined);
    assert.strictEqual(await visit('admin-problem-list','/admin/problems'), undefined);
  }
  state.userInfo.roleList = ['default_user'];
  assert.strictEqual(getters.canManageCourses, false);
  assert.strictEqual((await visit('admin-course','/admin/course')).path, '/admin/login');
  state.userInfo.roleList = ['course_admin'];
  state.token = '';
  assert.strictEqual(getters.canManageCourses, false);
  assert.strictEqual((await visit('admin-course','/admin/course')).path, '/admin/login');
  assert(!read('views/oj/course/CourseList.vue').includes('canManageCourses'));
  const nav = read('components/oj/common/NavBar.vue');
  assert(nav.includes('v-if="canManageCourses" command="/admin"'));
  assert(!nav.includes('command="/admin/course"'));
  const component = read('views/admin/course/CourseAdmin.vue').match(/<script>([\s\S]*?)<\/script>/)[1]
    .replace(/^import .*$/gm, '').replace('export default', 'module.exports =');
  const ctx = {module: {exports: {}}, api: {}};
  vm.runInNewContext(component, ctx);
  const canPublish = ctx.module.exports.methods.canPublish;
  for (const status of ['PENDING', 'REJECTED', 'NOT_REQUIRED']) {
    assert.strictEqual(canPublish.call({isAdminRole: false}, {reviewStatus: status}), false);
  }
  assert.strictEqual(canPublish.call({isAdminRole: false}, {reviewStatus: 'APPROVED'}), true);
  assert.strictEqual(canPublish.call({isAdminRole: true}, {reviewStatus: 'NOT_REQUIRED'}), true);
  assert.strictEqual(canPublish.call({isAdminRole: true}, {reviewStatus: 'PENDING'}), false);
  assert.strictEqual((read('views/admin/general/User.vue').match(/:value="1011"/g) || []).length, 2);
  const view = read('views/admin/course/CourseAdmin.vue');
  assert(view.includes('v-if="isSuperAdmin" size="mini" type="primary" plain @click="openManagers(s.row)"'));
  const methods = ctx.module.exports.methods;
  const calls = [];
  ctx.api.admin_getCourseManagers = cid => { calls.push(['list', cid]); return Promise.resolve({data:{data:[]}}); };
  ctx.api.admin_grantCourseManager = (cid, username) => { calls.push(['grant',cid,username]); return Promise.resolve(); };
  ctx.api.admin_revokeCourseManager = (cid, uid) => { calls.push(['revoke',cid,uid]); return Promise.resolve(); };
  const instance = {
    isSuperAdmin: false, managerUsername: 'delegate', grantingManager: false, managerCourse: {id: 7},
    $confirm: () => Promise.resolve(), $message: {success() {}}
  };
  for (const name of ['openManagers','loadManagers','grantManager','revokeManager']) instance[name] = methods[name].bind(instance);
  instance.openManagers({id: 7}); instance.grantManager(); instance.revokeManager({uid:'d'});
  assert.strictEqual(calls.length, 0);
  instance.isSuperAdmin = true;
  instance.openManagers({id: 7, title: 'Course'});
  instance.managerUsername = ' delegate ';
  instance.grantManager(); instance.grantManager();
  await new Promise(setImmediate);
  assert.deepStrictEqual(calls.filter(x => x[0] === 'grant'), [['grant',7,'delegate']]);
  instance.revokeManager({uid:'d'});
  await new Promise(setImmediate);
  assert.deepStrictEqual(calls.filter(x => x[0] === 'revoke'), [['revoke',7,'d']]);
  console.log('Course admin route, role and delegation tests passed');
})().catch(err => {console.error(err); process.exit(1);});
