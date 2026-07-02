import { createRouter, createWebHistory } from 'vue-router'
import DashboardView from '../views/DashboardView.vue'
import AccessPointsView from '../views/AccessPointsView.vue'
import ApDetailView from '../views/ApDetailView.vue'
import WirelessView from '../views/WirelessView.vue'
import LoginView from '../views/LoginView.vue'
import ClientsView from '../views/ClientsView.vue'
import FirmwareView from '../views/FirmwareView.vue'
import NativeConfigView from '../views/NativeConfigView.vue'
import ApModelsView from '../views/ApModelsView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: LoginView, meta: { title: '登录', public: true } },
    { path: '/', component: DashboardView, meta: { title: '运行总览' } },
    { path: '/aps', component: AccessPointsView, meta: { title: 'AP管理' } },
    { path: '/aps/:mac', component: ApDetailView, meta: { title: 'AP详情' } },
    { path: '/ap-models', component: ApModelsView, meta: { title: 'AP型号管理' } },
    { path: '/wireless', component: WirelessView, meta: { title: '无线服务' } }
    ,{ path: '/clients', component: ClientsView, meta: { title: '无线客户端' } }
    ,{ path: '/firmware', component: FirmwareView, meta: { title: '固件管理' } }
    ,{ path: '/native-configs', component: NativeConfigView, meta: { title: '原生配置' } }
  ]
})
router.beforeEach(to => {
  if (!to.meta.public && !localStorage.getItem('ac-basic-token')) return '/login'
})
export default router
