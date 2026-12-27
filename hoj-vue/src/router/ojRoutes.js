import Home from '@/views/oj/Home.vue'
import SetNewPassword from "@/views/oj/user/SetNewPassword.vue"
import UserHome from "@/views/oj/user/UserHome.vue"
import Setting from "@/views/oj/user/Setting.vue"
import ProblemLIst from "@/views/oj/problem/ProblemList.vue"
import Logout from "@/views/oj/user/Logout.vue"
import SubmissionList from "@/views/oj/status/SubmissionList.vue"
import SubmissionDetails from "@/views/oj/status/SubmissionDetails.vue"
import ContestList from "@/views/oj/contest/ContestList.vue"
import Problem from "@/views/oj/problem/Problem.vue"
import ACMRank from "@/views/oj/rank/ACMRank.vue"
import OIRank from "@/views/oj/rank/OIRank.vue"
import TotalRank from "@/views/oj/rank/TotalRank.vue"
import ClipboardList from "@/views/oj/clipboard/ClipboardList.vue"
import ClipboardDetail from "@/views/oj/clipboard/ClipboardDetail.vue"
import ContestDetails from "@/views/oj/contest/ContestDetails.vue"
import ACMScoreBoard from "@/views/oj/contest/outside/ACMScoreBoard.vue"
import OIScoreBoard from "@/views/oj/contest/outside/OIScoreBoard.vue"
import ContestProblemList from "@/views/oj/contest/children/ContestProblemList.vue"
import ContestRank from "@/views/oj/contest/children/ContestRank.vue"
import ACMInfoAdmin from "@/views/oj/contest/children/ACMInfoAdmin.vue"
import Announcements from "@/components/oj/common/Announcements.vue"
import ContestComment from "@/views/oj/contest/children/ContestComment.vue"
import ContestPrint from "@/views/oj/contest/children/ContestPrint.vue"
import ContestAdminPrint from "@/views/oj/contest/children/ContestAdminPrint.vue"
import ScrollBoard from "@/views/oj/contest/children/ScrollBoard.vue"
import ContestRejudgeAdmin from "@/views/oj/contest/children/ContestRejudgeAdmin.vue"
import DiscussionList from "@/views/oj/discussion/discussionList.vue"
import Discussion from "@/views/oj/discussion/discussion.vue"
import Introduction from "@/views/oj/about/Introduction.vue"
import Developer from "@/views/oj/about/Developer.vue"
import Message from "@/views/oj/message/message.vue"
import UserMsg from "@/views/oj/message/UserMsg.vue"
import SysMsg from "@/views/oj/message/SysMsg.vue"
import TrainingList from "@/views/oj/training/TrainingList.vue"
import TrainingDetails from "@/views/oj/training/TrainingDetails.vue"
import TrainingProblemList from "@/views/oj/training/TrainingProblemList.vue"
import TrainingRank from "@/views/oj/training/TrainingRank.vue"
import GroupList from '@/views/oj/group/GroupList.vue'
import GroupDetails from '@/views/oj/group/GroupDetails.vue'
import GroupAnnouncementList from '@/views/oj/group/children/GroupAnnouncementList.vue'
import GroupProblemList from '@/views/oj/group/children/GroupProblemList.vue'
import GroupTrainingList from '@/views/oj/group/children/GroupTrainingList.vue'
import GroupContestList from '@/views/oj/group/children/GroupContestList.vue'
import GroupDiscussionList from '@/views/oj/group/children/GroupDiscussionList.vue'
import GroupMemberList from '@/views/oj/group/children/GroupMemberList.vue'
import GroupSetting from '@/views/oj/group/children/GroupSetting.vue'
import GroupRank from '@/views/oj/group/children/GroupRank.vue'
import Certificate from "@/views/oj/certificate/Certificate.vue"
import QuizHistory from '@/views/oj/quiz/QuizHistory.vue'
import QuizAttemptDetail from '@/views/oj/quiz/QuizAttemptDetail.vue'
import QuizList from "@/views/oj/quiz/QuizList.vue"
import QuizDetail from "@/views/oj/quiz/QuizDetail.vue"
import QuizPaperList from "@/views/oj/quiz/QuizPaperList.vue"
import QuizPaperDetail from "@/views/oj/quiz/QuizPaperDetail.vue"
import QuizPaperResult from "@/views/oj/quiz/QuizPaperResult.vue"

import MxCourseList from '@/views/oj/course/CourseList.vue'
import MxCourseDetail from '@/views/oj/course/CourseDetail.vue'
import MxCourseLearning from '@/views/oj/course/CourseLearning.vue'
import MxCourseUser from '@/views/oj/course/CourseUser.vue'
import SoftwareDownload from '@/views/oj/software/SoftwareDownload.vue'

import NotFound from "@/views/404.vue"

const quizRoutes = [
  {
    path: '/quiz',
    name: 'QuizList',
    component: QuizList,
    meta: { title: 'Objective Quiz' }
  },
  {
    path: '/quiz/paper',
    name: 'QuizPaperList',
    component: QuizPaperList,
    meta: { title: 'Objective Quiz Papers' }
  },
  {
    path: '/quiz/paper/:paperId/result/:resultToken',
    name: 'QuizPaperResult',
    component: QuizPaperResult,
    meta: { title: 'Quiz Paper Review', requireAuth: true }
  },
  {
    path: '/quiz/paper/:paperId',
    name: 'QuizPaperDetail',
    component: QuizPaperDetail,
    meta: { title: 'Quiz Paper' }
  },
  {
    path: '/quiz/history',
    name: 'QuizHistory', component: QuizHistory, meta: {title: '作答记录', requireAuth:true}
  },
  {
    path: '/quiz/history/:attemptId',
    name: 'QuizAttemptDetail', component: QuizAttemptDetail, meta: {title: '作答复盘', requireAuth:true}
  },
  {
    path: '/quiz/:quizId',
    name: 'QuizDetail',
    component: QuizDetail,
    meta: { title: 'Quiz Detail' }
  },
]

const groupQuizRoutes = quizRoutes.map(route => ({
  ...route,
  path: route.path.slice(1),
  name: 'Group' + route.name,
  meta: { ...route.meta, requireAuth: true, groupQuiz: true }
}))

const ojRoutes = [
  { path: '/mx-course', name: 'MxCourseList', component: MxCourseList, meta: { title: 'Course' } },
  { path: '/mx-course/user/:tab?', name: 'MxCourseUser', component: MxCourseUser, meta: { title: 'Course' } },
  { path: '/mx-course/:id', name: 'MxCourseDetail', component: MxCourseDetail, meta: { title: 'Course' } },
  { path: '/mx-course/:id/learning/:lessonId', name: 'MxCourseLearning', component: MxCourseLearning, meta: { title: 'Course' } },
  { path: '/software', name: 'SoftwareDownload', component: SoftwareDownload, meta: { title: 'Software' } },
  {
    path: '/',
    redirect: '/home',
    component: Home,
    meta: { title: 'Home' }
  },
  {
    path: '/home',
    name: 'Home',
    component: Home,
    meta: { title: 'Home' }
  },
  {
    path: '/problem',
    name: 'ProblemList',
    component: ProblemLIst,
    meta: { title: 'Problem' }
  },
  {
    path: '/problem/:problemID',
    name: 'ProblemDetails',
    component: Problem,
    meta: { title: 'Problem Details' }
  },
  {
    name: 'TrainingFullProblemDetails',
    path: '/course/:trainingID/problem/:problemID/full-screen',
    component: Problem,
    meta: { title: 'Training Problem Details', fullScreenSource: 'training'}
  },
  {
    name: 'ContestFullProblemDetails',
    path: '/contest/:contestID/problem/:problemID/full-screen',
    component: Problem,
    meta: { title: 'Contest Problem Details', fullScreenSource: 'contest'}
  },
  {
    name: 'GroupFullProblemDetails',
    path: '/group/:groupID/problem/:problemID/full-screen',
    component: Problem,
    meta: { title: 'Group Problem Details', fullScreenSource: 'group' }
  },
  {
    name: 'GroupTrainingFullProblemDetails',
    path: '/group/:groupID/training/:trainingID/problem/:problemID/full-screen',
    component: Problem,
    meta: { title: 'Group Training Problem Details', fullScreenSource: 'training'}
  },
  {
    path: '/course',
    name: 'TrainingList',
    component: TrainingList,
    meta: { title: 'Training' }
  },

  {
    name: 'TrainingDetails',
    path: '/course/:trainingID/',
    component:TrainingDetails,
    meta: {title: 'Training Details'},
    children: [
      {
        name: 'TrainingProblemList',
        path: 'problems',
        component: TrainingProblemList,
        meta: { title: 'Training Problem' }
      },
      {
        name: 'TrainingProblemDetails',
        path: 'problem/:problemID',
        component: Problem,
        meta: { title: 'Training Problem Details' }
      },
      {
        name: 'TrainingRank',
        path: 'rank',
        component: TrainingRank,
        meta: { title: 'Training Rank' }
      }
    ]
  },
  {
    path: '/contest',
    name: 'ContestList',
    component: ContestList,
    meta: { title: 'Contest' }
  },
  {
    path: '/contest/acm-scoreboard/:contestID',
    name: 'ACMScoreBoard',
    component: ACMScoreBoard,
    meta: { title: 'ACM Contest ScoreBoard' }
  },
  {
    path: '/contest/oi-scoreboard/:contestID',
    name: 'OIScoreBoard',
    component: OIScoreBoard,
    meta: { title: 'OI Contest ScoreBoard' }
  },
  {
    name: 'ContestDetails',
    path: '/contest/:contestID/',
    component:ContestDetails,
    meta: {title: 'Contest Details',requireAuth:true},
    children: [
      {
        name: 'ContestSubmissionList',
        path: 'submissions',
        component: SubmissionList,
        meta: { title: 'Contest Submission' }
      },
      {
        name: 'ContestSubmissionDetails',
        path: 'problem/:problemID/submission-detail/:submitID',
        component: SubmissionDetails,
        meta: { title: 'Contest Submission Details' }
      },
      {
        name: 'ContestProblemList',
        path: 'problems',
        component: ContestProblemList,
        meta: { title: 'Contest Problem' }
      },
      {
        name: 'ContestProblemDetails',
        path: 'problem/:problemID/',
        component: Problem,
        meta: { title: 'Contest Problem Details' }
      },
      {
        name: 'ContestAnnouncementList',
        path: 'announcements',
        component: Announcements,
        meta: { title: 'Contest Announcement' }
      },
      {
        name: 'ContestRank',
        path: 'rank',
        component: ContestRank,
        meta: { title: 'Contest Rank' }
      },
      {
        name: 'ContestACInfo',
        path: 'ac-info',
        component: ACMInfoAdmin,
        meta: { title: 'Contest AC Info'}
      },
      {
        name:'ContestRejudgeAdmin',
        path:'rejudge',
        component:ContestRejudgeAdmin,
        meta: { title: 'Contest Rejudge',requireSuperAdmin:true }
      },
      {
        name: 'ContestComment',
        path:'comment',
        component: ContestComment,
        meta: { title: 'Contest Comment', access:'contestComment'}
      },
      {
        name: 'ContestPrint',
        path:'print',
        component: ContestPrint,
        meta: { title: 'Contest Print'}
      },
      {
        name: 'ContestAdminPrint',
        path:'admin-print',
        component: ContestAdminPrint,
        meta: { title: 'Contest Admin Print'}
      },
      {
        name: 'ScrollBoard',
        path:'scroll-board',
        component: ScrollBoard,
        meta: { title: 'Contest Scroll Board'}
      }
    ]
  },
  {
    path: '/status',
    name: 'SubmissionList',
    component: SubmissionList,
    meta: { title: 'Status' }
  },
  {
    path: '/submission-detail/:submitID',
    name: 'SubmissionDetails',
    component: SubmissionDetails,
    meta: {title: 'Submission Details' }
  },
  {
    path: '/acm-rank',
    name: 'ACM Rank',
    component: ACMRank,
    meta: { title: 'ACM Rank' }
  },
  {
    path: '/oi-rank',
    name: 'OI Rank',
    component: OIRank,
    meta: { title: 'OI Rank' }
  },
  {
    path: '/total-rank',
    name: 'Total Rank',
    component: TotalRank,
    meta: { title: 'Total Rank' }
  },
  {
    path: '/reset-password',
    name: 'SetNewPassword',
    component: SetNewPassword,
    meta: { title: 'Reset Password' }
  },
  {
    name: 'UserHome',
    path: '/user-home',
    component: UserHome,
    meta: { title: 'User Home' }
  },
  {
    name: 'Setting',
    path: '/setting',
    component: Setting,
    meta: { requireAuth: true, title: 'Setting' }
  },
  {
    name: 'ClipboardList',
    path: '/clipboard',
    component: ClipboardList,
    meta: { requireAuth: true, title: 'Cloud Clipboard' }
  },
  {
    name: 'ClipboardDetails',
    path: '/clipboard/:clipboardID',
    component: ClipboardDetail,
    meta: { requireAuth: true, title: 'Clipboard Detail' }
  },
  {
    name: 'RealNameAuth',
    path: '/real-name-auth',
    component: () => import('@/views/oj/user/RealNameAuth.vue'),
    meta: { title: 'Real Name Authentication' }
  },
  {
    name: 'Logout',
    path: '/logout',
    component: Logout,
    meta: { requireAuth: true, title: 'Logout' }
  },
  {
    path: '/discussion',
    name: 'AllDiscussion',
    meta: {title: 'Discussion', access:'discussion'},
    component:DiscussionList
  },
  {
    path: '/discussion/:problemID',
    name: 'ProblemDiscussion',
    meta: {title: 'Discussion', access:'discussion'},
    component:DiscussionList
  },
  {
    path: '/discussion-detail/:discussionID',
    name:'DiscussionDetails',
    meta: {title: 'Discussion Details', access:'discussion'},
    component: Discussion
  },
  {
    path: '/about',
    name: 'About',
    component: Introduction,
    meta: { title: 'About' }
  },
  ...quizRoutes,
  {
    path: '/certificate',
    name: 'Certificate',
    component: Certificate,
    meta: { title: 'Certificate' }
  },
  {
    path: '/group',
    name: 'GroupList',
    component: GroupList,
    meta: { title: 'Group', requireAuth: true }
  },
  {
    path: '/group/:groupID',
    name: 'GroupDetails',
    component: GroupDetails,
    meta: {title: 'Group Details', requireAuth: true},
    children: [
      ...groupQuizRoutes,
      {
        path: 'announcement',
        name: 'GroupAnnouncementList',
        component: GroupAnnouncementList,
        meta: { title: 'Group Announcement' },
      },
      {
        path: 'problem',
        name: 'GroupProblemList',
        component: GroupProblemList,
        meta: { title: 'Group Problem' },
      },
      {
        name: 'GroupProblemDetails',
        path: 'problem/:problemID/',
        component: Problem,
        meta: { title: 'Group Problem Details' }
      },
      {
        path: 'training',
        name: 'GroupTrainingList',
        component: GroupTrainingList,
        meta: { title: 'Group Training' }
      },
      {
        name: 'GroupTrainingDetails',
        path: 'training/:trainingID/',
        component:TrainingDetails,
        meta: {title: 'Group Training Details'},
        children: [
          {
            name: 'GroupTrainingProblemList',
            path: 'problems',
            component: TrainingProblemList,
            meta: { title: 'Group Training Problem' }
          },
          {
            name: 'GroupTrainingProblemDetails',
            path: 'problem/:problemID/',
            component: Problem,
            meta: { title: 'Group Training Problem Details' }
          },
          {
            name: 'GroupTrainingRank',
            path: 'rank',
            component: TrainingRank,
            meta: { title: 'Group Training Rank' }
          }
        ]
      },
      {
        path: 'contest',
        name: 'GroupContestList',
        component: GroupContestList,
        meta: { title: 'Group Contest' }
      },
      {
        path: 'status',
        name: 'GroupSubmissionList',
        component: SubmissionList,
        meta: { title: 'Group Status' }
      },
      {
        path: 'submission-detail/:submitID',
        name: 'GroupSubmissionDetails',
        component: SubmissionDetails,
        meta: {title: 'Group Submission Details' }
      },
      {
        path: 'discussion',
        name: 'GroupDiscussionList',
        component: GroupDiscussionList,
        meta: { title: 'Group Discussion', access:'groupDiscussion' }
      },
      {
        path: 'discussion/:problemID',
        name: 'GroupProblemDiscussion',
        meta: {title: 'Group Discussion', access:'groupDiscussion'},
        component:GroupDiscussionList
      },
      {
        path: 'discussion-detail/:discussionID',
        name:'GroupDiscussionDetails',
        meta: {title: 'Group Discussion Details', access:'groupDiscussion'},
        component: Discussion
      },
      {
        path: 'member',
        name: 'GroupMemberList',
        component: GroupMemberList,
        meta: { title: 'Group Member' }
      },
      {
        path: 'setting',
        name: 'GroupSetting',
        component: GroupSetting,
        meta: { title: 'Group Setting' }
      },
      {
        path: 'rank',
        name: 'GroupRank',
        component: GroupRank,
        meta: { title: 'Group Rank' }
      },
    ]
  },
  {
    path: '/introduction',
    meta: {title: 'Introduction'},
    component:Introduction,
  },
  {
    path: '/developer',
    meta: {title: 'Developer'},
    component:Developer,
  },
  {
    name:'Message',
    path:'/message/',
    component:Message,
    meta: { requireAuth: true, title: 'Message' },
    children: [
      {
        name: 'DiscussMsg',
        path: 'discuss',
        component: UserMsg,
        meta: { requireAuth: true,title: 'Discuss Message' }
      },
      {
        name: 'ReplyMsg',
        path: 'reply',
        component: UserMsg,
        meta: { requireAuth: true,title: 'Reply Message' }
      },
      {
        name: 'LikeMsg',
        path: 'like',
        component: UserMsg,
        meta: { requireAuth: true,title: 'Like Message' }
      },
      {
        name: 'SysMsg',
        path: 'sys',
        component: SysMsg,
        meta: { requireAuth: true,title: 'System Message' }
      },
      {
        name: 'MineMsg',
        path: 'mine',
        component: SysMsg,
        meta: { requireAuth: true,title: 'Mine Message' }
      },
    ]
  },
  {
    path: '/sso/callback',
    name: 'SsoCallback',
    component: () => import('@/views/oj/common/SsoCallback.vue'),
    meta: { title: 'Akioi SSO 回调' }
  },
  {
    path: '/sso/login',
    name: 'SsoLogin',
    component: () => import('@/views/oj/common/SsoLogin.vue'),
    meta: { title: 'Akioi 单点登录' }
  },
  {
    path: '/whiteboard',
    name: 'Whiteboard',
    component: () => import('@/views/oj/common/Whiteboard.vue'),
    meta: { title: '在线画板' }
  },
  {
    path: '/domains',
    name: 'DomainList',
    component: () => import('@/views/oj/domain/DomainList.vue'),
    meta: { title: '域广场' }
  },
  {
    path: '/domain/manage',
    name: 'DomainManage',
    component: () => import('@/views/oj/domain/DomainManage.vue'),
    meta: { requireAuth: true, title: '域管理' }
  },
  {
    path: '*',
    meta: {title: '404'},
    component:NotFound,
    meta: { title: '404' }
  }
]
export default ojRoutes
