/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** 后端 API 地址（如 http://localhost:8123） */
  readonly VITE_API_BASE_URL?: string
  /** 协同编辑 WebSocket 地址（如 ws://localhost:8123） */
  readonly VITE_WS_BASE_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
