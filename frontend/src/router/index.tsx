import { lazy, Suspense } from 'react'
import { Routes, Route, Navigate } from 'react-router-dom'
import { Spin } from 'antd'
import { GuestRoute, ProtectedRoute } from './ProtectedRoute'
import { AdminLayout } from '../layouts/AdminLayout'

const LoginPage = lazy(() => import('../pages/Login').then((module) => ({ default: module.LoginPage })))
const RegisterPage = lazy(() => import('../pages/Register').then((module) => ({ default: module.RegisterPage })))
const UserManagement = lazy(() => import('../pages/UserManagement').then((module) => ({ default: module.UserManagement })))
const KnowledgeBase = lazy(() => import('../pages/KnowledgeBase').then((module) => ({ default: module.KnowledgeBase })))
const ChatPage = lazy(() => import('../pages/Chat').then((module) => ({ default: module.ChatPage })))

function PageFallback() {
  return (
    <div style={{ display: 'grid', minHeight: '45vh', placeItems: 'center' }}>
      <Spin size="large" tip="页面加载中" />
    </div>
  )
}

// ===== 应用路由配置 =====
export function AppRouter() {
  return (
    <Suspense fallback={<PageFallback />}>
      <Routes>
      {/* 公开路由：未登录才能访问 */}
      <Route
        path="/login"
        element={
          <GuestRoute>
            <LoginPage />
          </GuestRoute>
        }
      />
      <Route
        path="/register"
        element={
          <GuestRoute>
            <RegisterPage />
          </GuestRoute>
        }
      />

      {/* 受保护路由：需要登录（管理后台） */}
      <Route
        path="/admin"
        element={
          <ProtectedRoute>
            <AdminLayout />
          </ProtectedRoute>
        }
      >
        {/* 默认：工作台 */}
        <Route
          index
          element={
            <div style={{ textAlign: 'center', padding: 60 }}>
              <h2>欢迎使用校园问答助手管理后台</h2>
              <p style={{ color: '#888', marginTop: 12 }}>
                请从左侧菜单选择功能模块
              </p>
            </div>
          }
        />
        <Route path="users" element={<UserManagement />} />
        <Route path="knowledge" element={<KnowledgeBase />} />
      </Route>

      {/* 智能问答：所有登录用户可访问 */}
      <Route
        path="/chat"
        element={
          <ProtectedRoute>
            <AdminLayout />
          </ProtectedRoute>
        }
      >
        <Route index element={<ChatPage />} />
      </Route>

      {/* 兜底：所有不认识的路径 → 重定向到 /admin */}
      <Route path="*" element={<Navigate to="/admin" replace />} />
      </Routes>
    </Suspense>
  )
}
