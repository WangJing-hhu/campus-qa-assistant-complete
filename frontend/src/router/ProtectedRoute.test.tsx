import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it } from 'vitest'
import { useAuthStore } from '../store/auth'
import { AdminRoute } from './ProtectedRoute'

function renderAdminRoute() {
  return render(
    <MemoryRouter initialEntries={['/admin/users']}>
      <Routes>
        <Route path="/login" element={<div>登录页</div>} />
        <Route path="/chat" element={<div>问答页</div>} />
        <Route
          path="/admin/users"
          element={<AdminRoute><div>用户管理页</div></AdminRoute>}
        />
      </Routes>
    </MemoryRouter>,
  )
}

describe('AdminRoute', () => {
  beforeEach(() => {
    useAuthStore.setState({ token: null, user: null })
  })

  it('redirects guests to login', () => {
    renderAdminRoute()
    expect(screen.getByText('登录页')).toBeInTheDocument()
  })

  it('redirects ordinary users to chat', () => {
    useAuthStore.getState().login('user-token', {
      id: 2,
      username: 'student',
      email: 'student@example.test',
      role: 'user',
      status: 1,
      createTime: '',
    })
    renderAdminRoute()
    expect(screen.getByText('问答页')).toBeInTheDocument()
  })

  it('allows administrators to open admin pages', () => {
    useAuthStore.getState().login('admin-token', {
      id: 1,
      username: 'admin',
      email: 'admin@example.test',
      role: 'admin',
      status: 1,
      createTime: '',
    })
    renderAdminRoute()
    expect(screen.getByText('用户管理页')).toBeInTheDocument()
  })
})
