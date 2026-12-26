<template>
  <Card>
    <Space>
      <Input
        v-model:value="state.searchName"
        placeholder="请输入乘客姓名"
        allow-clear
      ></Input>
      <Button @click="searchPassenger">查询</Button>
      <Button type="primary" @click="router.push('/addPassenger?type=create')">
        <template #icon><PlusOutlined /></template>
        添加
      </Button>
      <Button
        danger
        :disabled="loading || deleting || !state.selectedRowKeys.length"
        @click="confirmDelete(state.selectedRowKeys)"
      >
        <template #icon><DeleteOutlined /></template>
        批量删除</Button
      >
    </Space>
    <Table
      :loading="loading"
      :row-selection="{
        selectedRowKeys: state.selectedRowKeys,
        onChange: onSelectChange
      }"
      :style="{ marginTop: '20px' }"
      :columns="column"
      :data-source="passengerList"
      :pagination="false"
    >
      <template #idType="{ text }">
        <span>{{ text === 0 ? '中国居民身份证' : '其他' }}</span></template
      >
      <template #edit="{ text, record }">
        <Button
          type="text"
          danger
          :aria-label="'删除乘车人' + record.realName"
          :disabled="loading || deleting"
          @click="confirmDelete([record.id])"
        >
          <DeleteOutlined />
        </Button>
        <span
          @click="() => router.push(`/addPassenger?type=edit&id=${record.id}`)"
          :style="{ cursor: 'pointer' }"
          ><EditOutlined /></span
      ></template>
    </Table>
    <Modal
      :visible="!!pending.length"
      title="确认删除乘车人"
      :closable="!deleting"
      :mask-closable="false"
      :keyboard="!deleting"
      @cancel="pending = []"
    >
      <p>确定从常用乘车人中移除以下 {{ pending.length }} 人吗？</p>
      <p>{{ pending.map(item => item.realName).join('、') }}</p>
      <template #footer>
        <Button :disabled="deleting" @click="pending = []">取消</Button>
        <Button type="primary" danger :loading="deleting" @click="removePassengers">
          确认删除
        </Button>
      </template>
    </Modal>
  </Card>
</template>

<script setup>
import { Card, Input, Button, Space, Table, Modal, message } from 'ant-design-vue'
import {
  PlusOutlined,
  DeleteOutlined,
  EditOutlined
} from '@ant-design/icons-vue'
import { useRouter } from 'vue-router'
import { fetchPassengerList, fetchDeletePassenger } from '@/service/index'
import { onMounted, reactive, ref } from 'vue'

const pending = ref([])
const deleting = ref(false)
const passengerList = ref([])
const loading = ref(false)
const state = reactive({
  selectedRowKeys: [],
  searchName: ''
})

onMounted(() => {
  getPassengerList()
})

const getPassengerList = async () => {
  if (loading.value) return
  loading.value = true
  try {
    const res = await fetchPassengerList()
    if (!res.success) return message.error(res.message || '列表加载失败，请重新查询')
    state.selectedRowKeys = []
    passengerList.value = res.data.map(item => ({ ...item, key: item.id }))
  } catch (error) {
    if (![401, 503].includes(error.response?.status)) {
      message.error('列表加载失败，请重新查询')
    }
  } finally {
    loading.value = false
  }
}

const confirmDelete = (keys) => {
  if (loading.value || deleting.value || pending.value.length) return
  const selected = new Set(keys)
  pending.value = passengerList.value.filter(item => selected.has(item.id))
}

const removePassengers = async () => {
  if (deleting.value || !pending.value.length) return
  deleting.value = true
  try {
    const ids = pending.value.map(item => String(item.id))
    const res = await fetchDeletePassenger({ ids })
    if (!res.success) return message.error(res.message || '删除失败，请重新查询')
    state.selectedRowKeys = []
    state.searchName = ''
    passengerList.value = []
    message.success('删除操作完成')
    await getPassengerList()
  } catch (error) {
    if (![401, 503].includes(error.response?.status)) {
      message.error('删除结果未确认，请重新查询乘车人列表')
    }
  } finally {
    pending.value = []
    deleting.value = false
  }
}

const router = useRouter()
const column = [
  { title: '序号', dataIndex: 'id' },
  { title: '姓名', dataIndex: 'realName' },
  { title: '证件类型', dataIndex: 'idType', slots: { customRender: 'idType' } },
  { title: '证件号码', dataIndex: 'idCard' },
  { title: '手机电话', dataIndex: 'phone' },
  { title: '操作', dataIndex: 'edit', slots: { customRender: 'edit' } }
]
const onSelectChange = (value) => {
  state.selectedRowKeys = value
}

const searchPassenger = () => {
  state.selectedRowKeys = []
  if (state.searchName) {
    passengerList.value =
      passengerList.value.filter(
        (item) => item.realName.indexOf(state.searchName) !== -1
      ) ?? []
  } else {
    getPassengerList()
  }
}
</script>

<style lang="scss" scoped></style>
