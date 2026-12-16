<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useConnectionStore } from '../stores/connectionStore'
import { hasModelKey, setModelKey } from '../api/localStore'

const visible = defineModel<boolean>({ required: true })
const store = useConnectionStore()

const remoteUrl = ref('')
const remoteToken = ref('')
const modelKey = ref('')
const keyStored = ref(false)

onMounted(async () => {
  remoteUrl.value = store.remoteBaseUrl
  keyStored.value = await hasModelKey('default')
})

async function saveModelKey(): Promise<void> {
  if (!modelKey.value.trim()) return
  try {
    await setModelKey('default', modelKey.value.trim())
    modelKey.value = ''
    keyStored.value = true
    ElMessage.success('模型 Key 已加密保存（不回显明文）')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  }
}

async function switchLocal(): Promise<void> {
  await store.useLocal()
  if (!store.statusError) ElMessage.success('已切换本机模式')
}

async function switchRemote(): Promise<void> {
  if (!remoteUrl.value.trim() || !remoteToken.value.trim()) {
    ElMessage.warning('请填写远端地址与登录 Token')
    return
  }
  await store.useRemote(remoteUrl.value.trim(), remoteToken.value.trim())
  ElMessage.success('已切换远端模式')
}
</script>

<template>
  <el-drawer v-model="visible" title="设置" size="420px">
    <section class="settings-section">
      <h3>连接模式</h3>
      <p class="settings-current">
        当前：{{ store.connection.mode === 'local' ? '本机内嵌 Agent' : '远端 app-caption' }}
        <el-tag size="small" :type="store.ready ? 'success' : 'danger'">
          {{ store.ready ? '就绪' : '未就绪' }}
        </el-tag>
      </p>
      <el-button :loading="store.switching" @click="switchLocal">本机模式</el-button>
      <el-form label-position="top" class="settings-remote">
        <el-form-item label="远端地址">
          <el-input v-model="remoteUrl" placeholder="https://caption.example.com" />
        </el-form-item>
        <el-form-item label="登录 Token">
          <el-input v-model="remoteToken" type="password" show-password placeholder="app-caption 登录凭证" />
        </el-form-item>
        <el-button type="primary" :loading="store.switching" @click="switchRemote">
          远端模式
        </el-button>
      </el-form>
    </section>

    <section class="settings-section">
      <h3>模型 Key（安全存储）</h3>
      <p class="settings-hint">
        {{ keyStored ? '已保存（加密，永不回显）' : '尚未保存' }}；仅注入本机 Agent 子进程内存。
      </p>
      <el-input
        v-model="modelKey"
        type="password"
        show-password
        autocomplete="off"
        placeholder="输入新的模型 API Key"
      />
      <el-button class="settings-save" type="primary" :disabled="!modelKey.trim()" @click="saveModelKey">
        加密保存
      </el-button>
    </section>

    <section class="settings-section">
      <h3>授权工作区</h3>
      <el-button @click="store.addWorkspace()">选择授权目录</el-button>
      <ul class="workspace-list">
        <li v-for="ws in store.workspaces" :key="ws.id" class="workspace-item">
          <el-switch
            :model-value="ws.enabled === 1"
            @change="(v: boolean) => store.toggleWorkspace(ws.id, v)"
          />
          <span class="workspace-path">{{ ws.dir_path }}</span>
        </li>
      </ul>
      <p class="settings-hint">目录变更后需切回本机模式重启 Agent 生效。</p>
    </section>
  </el-drawer>
</template>

<style scoped>
.settings-section {
  margin-bottom: var(--space-6);
}

.settings-section h3 {
  margin: 0 0 var(--space-2);
  font-size: 15px;
}

.settings-current {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.settings-remote {
  margin-top: var(--space-3);
}

.settings-hint {
  color: var(--color-muted-foreground);
  font-size: 12px;
}

.settings-save {
  margin-top: var(--space-2);
}

.workspace-list {
  list-style: none;
  margin: var(--space-2) 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.workspace-item {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.workspace-path {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
}
</style>
