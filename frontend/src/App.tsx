import { BrowserRouter } from 'react-router-dom'
import { ConfigProvider, App as AntdApp } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import { AppRouter } from './router'
import './index.css'

export default function App() {
  return (
    <ConfigProvider
      locale={zhCN}
      theme={{
        token: {
          colorPrimary: '#1769aa',
          colorInfo: '#1769aa',
          colorSuccess: '#2d8a64',
          colorWarning: '#b98232',
          colorError: '#cf4c4c',
          colorText: '#1d2b3a',
          colorTextSecondary: '#687789',
          colorBgLayout: '#f3f6f9',
          borderRadius: 10,
          fontSize: 14,
          controlHeight: 38,
        },
        components: {
          Layout: { headerBg: '#ffffff', siderBg: '#0f2f4d' },
          Menu: { darkItemBg: '#0f2f4d', darkItemSelectedBg: '#1d6097' },
          Table: { headerBg: '#f4f7fa', headerColor: '#34475a' },
        },
      }}
    >
      <AntdApp>
        <BrowserRouter>
          <AppRouter />
        </BrowserRouter>
      </AntdApp>
    </ConfigProvider>
  )
}
