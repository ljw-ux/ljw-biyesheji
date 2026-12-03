<template>
  <el-container class="layout">
    <el-aside :width="isCollapse ? '64px' : '220px'" class="aside">
      <div class="logo" :class="{ mini: isCollapse }">
        <span class="logo-badge">生</span>
        <span v-show="!isCollapse">生活管理系统</span>
      </div>
      <el-menu :default-active="$route.path" router text-color="#c7cbf5"
        active-text-color="#ffffff" class="side-menu"
        :collapse="isCollapse" :collapse-transition="false">
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
      <!-- 侧边栏底部用户卡 -->
      <div class="aside-user" :class="{ mini: isCollapse }" @click="router.push('/profile')">
        <span class="aside-avatar">{{ (userStore.userInfo?.nickname || userStore.userInfo?.username || '生').slice(0, 1) }}</span>
        <span v-show="!isCollapse" class="aside-user-meta">
          <span class="aside-user-name">{{ userStore.userInfo?.nickname || userStore.userInfo?.username || '用户' }}</span>
          <span class="aside-user-sub">{{ userStore.userInfo?.username || '' }}</span>
        </span>
      </div>
    </el-aside>
    <el-container>
      <el-header class="header">
        <!-- 侧边栏折叠/展开按钮 -->
        <el-button :icon="isCollapse ? Expand : Fold" circle text @click="toggleSidebar" class="fold-btn" />
        <span class="page-title">{{ $route.meta.title }}</span>
        <div class="header-right">
          <span class="greeting">{{ greeting }}，{{ userStore.userInfo?.nickname || userStore.userInfo?.username || '同学' }}</span>
          <el-badge :value="notifStore.unread" :hidden="notifStore.unread === 0" :max="99">
            <el-button :icon="Bell" circle text @click="drawerVisible = true" />
          </el-badge>
          <el-dropdown @command="onCommand">
            <span class="user-info">
              <el-icon><User /></el-icon>
              {{ userStore.userInfo?.nickname || userStore.userInfo?.username || '用户' }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人设置</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>

    <!-- 通知中心抽屉 -->
    <el-drawer v-model="drawerVisible" title="通知中心" size="380px">
      <div class="notify-toolbar">
        <el-button size="small" type="primary" link :disabled="notifStore.unread === 0" @click="notifStore.readAll()">
          全部已读
        </el-button>
      </div>
      <el-empty v-if="notifStore.list.length === 0" description="暂无通知" />
      <div v-for="n in notifStore.list" :key="n.id" class="notify-item" :class="{ unread: !n.isRead }"
        @click="!n.isRead && notifStore.read(n.id)">
        <div class="notify-head">
          <el-tag size="small" :type="n.source === 'butler' ? 'success' : 'info'">
            {{ n.source === 'butler' ? '管家' : '系统' }}
          </el-tag>
          <span class="notify-title">{{ n.title }}</span>
        </div>
        <div class="notify-content">{{ n.content }}</div>
        <div class="notify-time">{{ n.createdAt?.replace('T', ' ').slice(0, 19) }}</div>
      </div>
      <div v-if="notifStore.list.length > 0" class="notify-more">
        <el-button v-if="notifStore.hasMore" size="small" text type="primary"
          :loading="notifStore.loadingMore" @click="notifStore.loadMore()">加载更多</el-button>
        <span v-else class="notify-end">— 没有更多了 —</span>
      </div>
    </el-drawer>
  </el-container>
</template>

<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, User, ArrowDown, Expand, Fold } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import { useNotificationStore } from '../stores/notification'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const notifStore = useNotificationStore()
const drawerVisible = ref(false)

// 侧边栏折叠状态（持久化到本地存储）
const isCollapse = ref(localStorage.getItem('sidebar-collapsed') === '1')
function toggleSidebar() {
  isCollapse.value = !isCollapse.value
  localStorage.setItem('sidebar-collapsed', isCollapse.value ? '1' : '0')
}

// 从路由表读取菜单（取当前布局下的子路由）
const menus = computed(() =>
  (router.options.routes.find((r) => r.path === '/')?.children || []).map((r) => ({
    path: '/' + r.path,
    title: r.meta?.title as string,
    icon: r.meta?.icon as string,
  })),
)

// 按当前时段变化的问候语
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

onMounted(() => {
  if (userStore.token && !userStore.userInfo) {
    userStore.fetchUserInfo().catch(() => {})
  }
  if (userStore.token) {
    notifStore.initWs(userStore.token).catch(() => {})
  }
})

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    notifStore.resetWs()
    userStore.logout()
    router.push('/login')
  } else if (cmd === 'profile') {
    router.push('/profile')
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.aside {
  background: var(--aside-gradient);
  display: flex;
  flex-direction: column;
  transition: width 0.2s;
}
.logo {
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  font-size: 16px;
  font-weight: bold;
  letter-spacing: 1px;
  flex-shrink: 0;
}
/* 折叠态 logo 只显示徽章并居中 */
.logo.mini {
  justify-content: center;
  padding: 0;
}
.logo-badge {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.18);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
}
.side-menu {
  border-right: none;
  background: transparent;
  padding: 8px 0;
  flex: 1;
  overflow-y: auto;
}
.side-menu :deep(.el-menu-item) {
  margin: 4px 10px;
  border-radius: 10px;
  height: 44px;
  transition: background 0.2s, color 0.2s;
}
.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
  background-color: rgba(255, 255, 255, 0.08) !important;
}
.side-menu :deep(.el-menu-item.is-active) {
  background: var(--brand-gradient);
  background-color: transparent;
  font-weight: 600;
}
/* 折叠态下菜单项收窄居中，避免图标偏移 */
.side-menu.el-menu--collapse :deep(.el-menu-item) {
  margin: 4px 6px;
  width: auto;
}
/* 侧边栏底部用户卡 */
.aside-user {
  flex-shrink: 0;
  margin: 8px 10px 14px;
  padding: 10px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  transition: background 0.2s;
}
.aside-user:hover {
  background: rgba(255, 255, 255, 0.16);
}
.aside-user.mini {
  justify-content: center;
  padding: 6px;
  margin: 8px 6px 14px;
}
.aside-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.aside-user-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.aside-user-name {
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.aside-user-sub {
  color: rgba(255, 255, 255, 0.55);
  font-size: 11px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  box-shadow: var(--shadow-header);
}
.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
}
/* 顶栏时段问候语 */
.greeting {
  font-size: 13px;
  color: #909399;
  white-space: nowrap;
}
/* 侧边栏折叠按钮与标题间距 */
.fold-btn {
  margin-right: 4px;
}
.user-info {
  display: flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: #606266;
}
.main {
  background: var(--page-bg);
  padding: 20px;
}
.notify-toolbar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}
.notify-item {
  padding: 10px 12px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 8px;
  border: 1px solid #ebeef5;
}
.notify-item.unread {
  background: var(--brand-light-9);
  border-color: var(--el-color-primary-light-7);
}
.notify-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.notify-title {
  font-weight: 600;
  font-size: 14px;
}
.notify-content {
  font-size: 13px;
  color: #606266;
  margin-top: 4px;
  white-space: pre-wrap;
}
.notify-time {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.notify-more {
  text-align: center;
  padding: 4px 0 8px;
}
.notify-end {
  font-size: 12px;
  color: #c0c4cc;
}
</style>
