import { PICTURE_EDIT_MESSAGE_TYPE_ENUM } from '@/constants/picture.ts'

export default class PictureEditWebSocket {
  private pictureId: number
  private socket: WebSocket | null
  private eventHandlers: any
  // 断线重连相关
  private reconnectAttempts = 0
  private reconnectTimer: number | null = null
  private manuallyClosed = false
  // 心跳续租相关：断网或关闭页面后心跳停止，服务端编辑锁会在 TTL 后自动释放
  private heartbeatTimer: number | null = null
  // 重连配置：最多重试次数与基础延迟（指数退避）
  private static readonly MAX_RECONNECT_ATTEMPTS = 5
  private static readonly RECONNECT_BASE_DELAY = 1000
  // 心跳间隔需小于服务端锁 TTL（30 秒）
  private static readonly HEARTBEAT_INTERVAL = 10_000

  constructor(pictureId: number) {
    this.pictureId = pictureId // 当前编辑的图片 ID
    this.socket = null // WebSocket 实例
    this.eventHandlers = {} // 自定义事件处理器
  }

  /**
   * 初始化 WebSocket 连接
   */
  connect() {
    // WebSocket 地址：通过环境变量 VITE_WS_BASE_URL 配置（见 .env.development / .env.production），
    // 未配置时兜底为本地开发地址
    const BASE_URL = import.meta.env.VITE_WS_BASE_URL || 'ws://localhost:8123'
    const url = `${BASE_URL}/api/ws/picture/edit?pictureId=${this.pictureId}`
    this.socket = new WebSocket(url)
    // 标记为自动连接（非手动关闭）
    this.manuallyClosed = false

    // 设置携带 cookie
    this.socket.binaryType = 'blob'

    // 监听连接成功事件
    this.socket.onopen = () => {
      console.log('WebSocket 连接已建立')
      // 连接成功后重置重连计数
      this.reconnectAttempts = 0
      // 启动心跳，定期续租编辑锁
      this.startHeartbeat()
      this.triggerEvent('open')
    }

    // 监听消息事件
    this.socket.onmessage = (event) => {
      const message = JSON.parse(event.data)
      console.log('收到消息:', message)

      // 根据消息类型触发对应事件
      const type = message.type
      this.triggerEvent(type, message)
    }

    // 监听连接关闭事件
    this.socket.onclose = (event) => {
      console.log('WebSocket 连接已关闭:', event)
      // 连接关闭后停止心跳，锁由服务端 TTL 兜底释放
      this.stopHeartbeat()
      this.triggerEvent('close', event)
      // 非手动关闭时自动重连（指数退避）
      this.scheduleReconnect()
    }

    // 监听错误事件
    this.socket.onerror = (error) => {
      console.error('WebSocket 发生错误:', error)
      this.triggerEvent('error', error)
    }
  }

  /**
   * 断线自动重连：采用指数退避策略，超过最大次数后停止并通知业务层
   */
  private scheduleReconnect() {
    if (this.manuallyClosed) {
      return
    }
    if (this.reconnectAttempts >= PictureEditWebSocket.MAX_RECONNECT_ATTEMPTS) {
      console.error('WebSocket 重连失败次数已达上限，停止重连')
      this.triggerEvent('reconnect_failed')
      return
    }
    const delay = PictureEditWebSocket.RECONNECT_BASE_DELAY * Math.pow(2, this.reconnectAttempts)
    this.reconnectAttempts++
    console.log(`将在 ${delay}ms 后进行第 ${this.reconnectAttempts} 次重连`)
    this.reconnectTimer = window.setTimeout(() => {
      this.connect()
    }, delay)
  }

  /**
   * 启动心跳：定时发送 HEARTBEAT，服务端据此续租编辑锁
   */
  private startHeartbeat() {
    this.stopHeartbeat()
    this.heartbeatTimer = window.setInterval(() => {
      if (this.socket && this.socket.readyState === WebSocket.OPEN) {
        this.socket.send(
          JSON.stringify({ type: PICTURE_EDIT_MESSAGE_TYPE_ENUM.HEARTBEAT })
        )
      }
    }, PictureEditWebSocket.HEARTBEAT_INTERVAL)
  }

  /**
   * 停止心跳
   */
  private stopHeartbeat() {
    if (this.heartbeatTimer !== null) {
      window.clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  /**
   * 关闭 WebSocket 连接（手动关闭，不再自动重连）
   */
  disconnect() {
    // 标记手动关闭，并取消未执行的重连任务
    this.manuallyClosed = true
    this.stopHeartbeat()
    if (this.reconnectTimer !== null) {
      window.clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
    if (this.socket) {
      this.socket.close()
      console.log('WebSocket 连接已手动关闭')
    }
  }

  /**
   * 发送消息到后端
   * @param {Object} message 消息对象
   */
  sendMessage(message: object) {
    if (this.socket && this.socket.readyState === WebSocket.OPEN) {
      this.socket.send(JSON.stringify(message))
      console.log('消息已发送:', message)
    } else {
      console.error('WebSocket 未连接，无法发送消息:', message)
    }
  }

  /**
   * 添加自定义事件监听
   * @param {string} type 消息类型
   * @param {Function} handler 消息处理函数
   */
  on(type: string, handler: (data?: any) => void) {
    if (!this.eventHandlers[type]) {
      this.eventHandlers[type] = []
    }
    this.eventHandlers[type].push(handler)
  }

  /**
   * 触发事件
   * @param {string} type 消息类型
   * @param {Object} data 消息数据
   */
  triggerEvent(type: string, data?: any) {
    const handlers = this.eventHandlers[type]
    if (handlers) {
      handlers.forEach((handler: any) => handler(data))
    }
  }
}
