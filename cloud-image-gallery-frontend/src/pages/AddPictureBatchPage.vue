<template>
  <!-- @author leisure -->
  <div id="addPictureBatchPage">
    <h2 style="margin-bottom: 16px">批量创建</h2>
    <!-- 任务参数表单 -->
    <a-form name="formData" layout="vertical" :model="formData" @finish="handleSubmit">
      <a-form-item label="导入方式">
        <a-radio-group v-model:value="formData.taskType" button-style="solid">
          <a-radio-button value="SCRAPE">关键词抓取</a-radio-button>
          <a-radio-button value="URL_LIST">URL 列表导入</a-radio-button>
        </a-radio-group>
      </a-form-item>
      <template v-if="formData.taskType === 'SCRAPE'">
        <a-form-item name="searchText" label="关键词">
          <a-input v-model:value="formData.searchText" placeholder="请输入关键词" allow-clear />
        </a-form-item>
        <a-form-item name="count" label="抓取数量">
          <a-input-number
            v-model:value="formData.count"
            placeholder="请输入数量"
            style="min-width: 180px"
            :min="1"
            :max="30"
            allow-clear
          />
        </a-form-item>
      </template>
      <a-form-item v-else label="图片 URL 列表">
        <a-textarea
          v-model:value="urlsText"
          :rows="6"
          placeholder="每行一个图片 URL，单次最多 30 个"
        />
      </a-form-item>
      <a-form-item name="namePrefix" label="名称前缀">
        <a-input
          v-model:value="formData.namePrefix"
          placeholder="请输入名称前缀，会自动补充序号"
          allow-clear
        />
      </a-form-item>
      <a-form-item>
        <a-button type="primary" html-type="submit" style="width: 100%" :loading="submitting">
          提交任务
        </a-button>
      </a-form-item>
    </a-form>

    <!-- 任务进度（提交后轮询） -->
    <a-card v-if="task" title="任务进度" style="margin-top: 24px">
      <a-progress :percent="progressPercent" :status="progressStatus" />
      <p>状态：{{ statusText }}</p>
      <p>
        总数：{{ task.totalCount || 0 }}，成功：{{ task.successCount || 0 }}，失败：{{
          task.failCount || 0
        }}
      </p>
      <p v-if="task.errorMessage" style="color: #ff4d4f; word-break: break-all">
        错误信息：{{ task.errorMessage }}
      </p>
      <a-button v-if="isFinished" type="link" style="padding-left: 0" @click="goHome">
        查看已导入的图片
      </a-button>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onUnmounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { getImportTaskUsingGet, submitImportTaskUsingPost } from '@/api/importTaskController.ts'
import { useRouter } from 'vue-router'

const formData = reactive<API.ImportTaskSubmitRequest>({
  taskType: 'SCRAPE',
  count: 10,
})
// URL 列表模式的输入内容，每行一个 URL
const urlsText = ref('')
// 当前任务进度
const task = ref<API.ImportTask>()
// 提交中（任务执行期间保持 loading）
const submitting = ref(false)
// 轮询定时器
let pollTimer: number | null = null

const router = useRouter()

const STATUS_TEXT: Record<string, string> = {
  PENDING: '等待执行',
  RUNNING: '执行中',
  SUCCESS: '全部成功',
  PARTIAL_SUCCESS: '部分成功',
  FAILED: '执行失败',
}

const statusText = computed(() => STATUS_TEXT[task.value?.status || ''] || '未知状态')

const isFinished = computed(() => {
  const status = task.value?.status
  return status === 'SUCCESS' || status === 'PARTIAL_SUCCESS' || status === 'FAILED'
})

const progressPercent = computed(() => {
  const currentTask = task.value
  if (!currentTask || !currentTask.totalCount) {
    return 0
  }
  const done = (currentTask.successCount || 0) + (currentTask.failCount || 0)
  return Math.min(100, Math.floor((done / currentTask.totalCount) * 100))
})

const progressStatus = computed<'success' | 'exception' | 'active'>(() => {
  const status = task.value?.status
  if (status === 'FAILED') {
    return 'exception'
  }
  if (status === 'SUCCESS' || status === 'PARTIAL_SUCCESS') {
    return 'success'
  }
  return 'active'
})

/**
 * 停止轮询
 */
const stopPolling = () => {
  if (pollTimer !== null) {
    window.clearInterval(pollTimer)
    pollTimer = null
  }
}

/**
 * 查询一次任务进度
 */
const queryTask = async (taskId: number) => {
  try {
    const res = await getImportTaskUsingGet({ taskId })
    if (res.data.code === 0 && res.data.data) {
      task.value = res.data.data
      if (isFinished.value) {
        stopPolling()
        submitting.value = false
        if (task.value.status === 'FAILED') {
          message.error('任务执行失败：' + (task.value.errorMessage || '未知原因'))
        } else {
          message.success(
            `任务完成，成功 ${task.value.successCount || 0} 张，失败 ${task.value.failCount || 0} 张`
          )
        }
      }
    } else {
      stopPolling()
      submitting.value = false
      message.error('查询任务失败：' + res.data.message)
    }
  } catch (e) {
    stopPolling()
    submitting.value = false
  }
}

/**
 * 提交任务表单
 */
const handleSubmit = async () => {
  if (submitting.value) {
    return
  }
  const isUrlList = formData.taskType === 'URL_LIST'
  let urls: string[] = []
  if (isUrlList) {
    urls = urlsText.value
      .split(/\r?\n/)
      .map((url) => url.trim())
      .filter((url) => !!url)
    if (urls.length === 0) {
      message.error('请至少填写一个图片 URL')
      return
    }
    if (urls.length > 30) {
      message.error('单次最多导入 30 个 URL')
      return
    }
  } else if (!formData.searchText || !formData.searchText.trim()) {
    message.error('请输入关键词')
    return
  }
  submitting.value = true
  stopPolling()
  try {
    const res = await submitImportTaskUsingPost({
      ...formData,
      urls: isUrlList ? urls : undefined,
    })
    if (res.data.code === 0 && res.data.data) {
      const taskId = res.data.data
      message.success('任务已提交，正在后台执行')
      // 立即查询一次，未完成则开始轮询
      await queryTask(taskId)
      if (!isFinished.value) {
        pollTimer = window.setInterval(() => queryTask(taskId), 1500)
      }
    } else {
      message.error('提交失败：' + res.data.message)
      submitting.value = false
    }
  } catch (e) {
    submitting.value = false
  }
}

const goHome = () => {
  router.push({ path: '/' })
}

onUnmounted(() => {
  stopPolling()
})
</script>

<style scoped>
#addPictureBatchPage {
  max-width: 720px;
  margin: 0 auto;
}
</style>
