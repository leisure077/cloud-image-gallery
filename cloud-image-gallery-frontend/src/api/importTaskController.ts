// @ts-ignore
/* eslint-disable */
import request from '@/request'

/** getImportTask GET /api/import/task/get */
export async function getImportTaskUsingGet(
  params: { taskId: number },
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseImportTask_>('/api/import/task/get', {
    method: 'GET',
    params: {
      ...params,
    },
    ...(options || {}),
  })
}

/** submitImportTask POST /api/import/task/submit */
export async function submitImportTaskUsingPost(
  body: API.ImportTaskSubmitRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseLong_>('/api/import/task/submit', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}
