import { message } from 'ant-design-vue'
import Axios from 'axios'
import { loginPath } from '../router/booking'

function redirectToLogin() {
  const { pathname, search } = window.location
  if (pathname === '/login') return
  message.error('用户未登录或已过期！')
  window.location.replace(loginPath(pathname, Object.fromEntries(new URLSearchParams(search))))
}

const initAxios = Axios.create({
  timeout: 1800000 //数据响应过期时间
  // baseURL: 'http://12306-rd.magestack.cn:9000'
  // headers: ['Authorization', Cookie.get('token') ?? null]
})

//请求拦截器
initAxios.interceptors.request.use(
  (config) => {
    //在发送之前做点什么
    return config
  },
  (error) => {
    //对请求错误做点什么
    return error
  }
)

//响应拦截器
initAxios.interceptors.response.use(
  (response) => {
    if (response.code === 401) {
      redirectToLogin()
    }
    return response
  },
  (error) => {
    const status = error.response?.status
    if (status === 503) {
      // 并发请求共用一条提示，保留当前页面及登录凭证。
      message.error({
        key: 'service-unavailable',
        content: error.config?.url === '/api/user-service/deletion'
          ? '服务暂时不可用，请稍后刷新页面核实注销结果。'
          : '服务暂时不可用，请稍后重试。',
        duration: 4
      })
    } else if (status === 401) {
      redirectToLogin()
    }
    return Promise.reject(error)
  }
)

// const http = Axios()

export default initAxios
