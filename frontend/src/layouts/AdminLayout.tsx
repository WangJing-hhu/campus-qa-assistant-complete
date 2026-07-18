import { useState } from 'react'
import { Outlet, useNavigate, useLocation } from 'react-router-dom'
import { Layout, Menu, Button, Dropdown } from 'antd'
import {
  TeamOutlined,
  FolderOutlined,
  MessageOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  DashboardOutlined,
} from '@ant-design/icons'
import { useAuthStore } from '../store/auth'
import type { MenuProps } from 'antd'
import '../styles/app-shell.css'

const { Header, Sider, Content } = Layout

export function AdminLayout() {
  const [collapsed, setCollapsed] = useState(false)
  const { user, logout, isAdmin } = useAuthStore()
  const navigate = useNavigate()
  const location = useLocation()

  const handleLogout = () => {
    logout()
    navigate('/login')
  }

  const userMenuItems: MenuProps['items'] = [
    { key: 'logout', icon: <LogoutOutlined />, label: '退出登录', onClick: handleLogout },
  ]

  const menuItems: MenuProps['items'] = [
    { key: '/admin', icon: <DashboardOutlined />, label: '工作台' },
    { key: '/chat', icon: <MessageOutlined />, label: '智能问答' },
    ...(isAdmin()
      ? [
          { key: '/admin/users', icon: <TeamOutlined />, label: '用户管理' },
          { key: '/admin/knowledge', icon: <FolderOutlined />, label: '知识库管理' },
        ]
      : []),
  ]

  const selectedKey = location.pathname.startsWith('/chat')
    ? '/chat'
    : location.pathname.startsWith('/admin/knowledge')
      ? '/admin/knowledge'
      : location.pathname.startsWith('/admin/users')
        ? '/admin/users'
        : '/admin'

  return (
    <Layout className="app-shell">
      <Sider
        trigger={null}
        collapsible
        collapsed={collapsed}
        width={220}
        className="app-sider"
      >
        <div className={`app-brand ${collapsed ? 'is-collapsed' : ''}`}>
          <span className="app-brand-mark">澜</span>
          {!collapsed && <span><strong>澜知</strong><small>LANZHI · HHU</small></span>}
        </div>

        <Menu
          theme="dark"
          mode="inline"
          selectedKeys={[selectedKey]}
          items={menuItems}
          onClick={({ key }) => navigate(key)}
          className="app-menu"
        />
      </Sider>

      <Layout>
        <Header className="app-header">
          <Button
            type="text"
            icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
            onClick={() => setCollapsed(!collapsed)}
          />

          <div className="app-header-copy">
            <span>让校园知识有据可循</span>
          </div>

          <Dropdown menu={{ items: userMenuItems }} placement="bottomRight">
            <span className="app-user-chip">
              <span className="app-user-avatar">{user?.username?.slice(0, 1).toUpperCase()}</span>
              <span><strong>{user?.username}</strong><small>{isAdmin() ? '管理员' : '校园用户'}</small></span>
            </span>
          </Dropdown>
        </Header>

        <Content className="app-content">
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  )
}
