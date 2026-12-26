<template>
  <Card>
    <Alert
      show-icon
      type="warning"
      message="如旅客身份信息未能在添加后的24小时内通过核验，请乘车人持有效身份证原件到车站办理身份核验。"
    ></Alert>
    <Card :bordered="false">
      <Form :label-col="{ span: 10 }" :wrapper-col="{ span: 4 }">
        <TypographyTitle :level="5">基本信息</TypographyTitle>
        <FormItem label="证件类型" v-bind="validateInfos.idType">
          <Select :disabled="disabled" v-model:value="formData.idType">
            <SelectOption :value="0">身份证</SelectOption>
          </Select>
        </FormItem>
        <FormItem label="姓名" v-bind="validateInfos.realName">
          <Input :disabled="disabled" v-model:value="formData.realName"></Input>
        </FormItem>
        <FormItem label="证件号码" v-bind="validateInfos.idCard">
          <Input :disabled="disabled" v-model:value="formData.idCard"></Input>
        </FormItem>
        <TypographyTitle :level="5">联系方式</TypographyTitle>
        <FormItem label="手机号" v-bind="validateInfos.phone">
          <Input v-model:value="formData.phone"></Input>
        </FormItem>
        <TypographyTitle :level="5">附加信息</TypographyTitle>
        <FormItem label="优惠(待)类型" v-bind="validateInfos.discountType">
          <Select :disabled="disabled" v-model:value="formData.discountType">
            <!-- <SelectOption :value="0">无优惠</SelectOption>
            <SelectOption :value="1">学生优惠</SelectOption> -->
            <SelectOption v-for="item in DISCOUNTS_TYPE" :value="item.value">
              {{ item.label }}</SelectOption
            >
          </Select>
        </FormItem>
        <Row align="center">
          <Space>
            <Button @click="() => router.push('/passenger')">取消</Button>
            <Button :disabled="!formReady" :loading="loading" type="primary" @click="onSubmit"
              >保存</Button
            ></Space
          >
        </Row>
      </Form>
    </Card>
  </Card>
</template>

<script setup>
import {
  Card,
  Alert,
  Form,
  TypographyTitle,
  FormItem,
  Select,
  Input,
  Button,
  Space,
  Row,
  SelectOption,
  message
} from 'ant-design-vue'

import { reactive, ref, onMounted } from 'vue'
import {
  fetchAddPassenger,
  fetchPassengerList,
  fetchEditPassenger
} from '@/service'
import { DISCOUNTS_TYPE } from '@/constants'
import { useRouter, useRoute } from 'vue-router'
const useForm = Form.useForm
const router = useRouter()
const { query } = useRoute()

const disabled = query.type === 'edit'

let formData = ref({
  realName: '',
  idType: undefined,
  discountType: undefined,
  phone: '',
  idCard: ''
})

const loading = ref(false)
const formReady = ref(!disabled)

const rulesRef = reactive({
  idCard: disabled ? [] : [
    { required: true, message: '请输入证件号码' },
    { transform: (value) => value?.trim(), pattern: /^(?:[0-9]{15}|[0-9]{17}[0-9Xx])$/, message: '请输入正确的身份证号码' }
  ],
  realName: [
    {
      required: true,
      min: 2,
      max: 16,
      transform: (value) => value?.trim(),
      whitespace: true,
      message: '请输入 2 至 16 个字符的姓名'
    }
  ],
  idType: [
    {
      required: true,
      message: '请完善信息'
    }
  ],
  discountType: [
    {
      required: true,
      message: '请完善信息'
    }
  ],
  phone: [
    {
      required: true,
      message: '格式不正确，请完善',
      pattern: /^1[3-9][0-9]{9}$/
    }
  ]
})

const { validate, validateInfos } = useForm(formData, rulesRef)

onMounted(async () => {
  if (!disabled) return
  const id = query.id
  if (typeof id !== 'string' || !id.trim()) {
    message.warning('缺少有效的乘车人 ID，请重新选择')
    return router.replace('/passenger')
  }

  try {
    const res = await fetchPassengerList()
    if (!res.success) {
      message.error(res.message || '乘车人信息加载失败，请刷新重试')
      return
    }
    const passenger = res.data.find((item) => String(item.id) === id)
    if (!passenger) {
      message.warning('未找到该乘车人，请重新选择')
      return router.replace('/passenger')
    }
    formData.value = { ...formData.value, ...passenger }
    formReady.value = true
  } catch (error) {
    if (![401, 503].includes(error.response?.status)) {
      message.error('乘车人信息加载失败，请刷新重试')
    }
  }
})

const onSubmit = async () => {
  if (!formReady.value || loading.value) return
  loading.value = true
  try {
    try {
      await validate()
    } catch {
      return
    }
    const { id, phone, realName, idType, idCard, discountType } = formData.value
    const res = disabled
      ? await fetchEditPassenger({ id, phone })
      : await fetchAddPassenger({
          realName: realName.trim(),
          idType,
          idCard: idCard.trim().toUpperCase(),
          phone,
          discountType
        })
    if (!res.success) {
      message.error(res.message || '保存失败')
      return
    }
    message.success(disabled ? '乘车人修改成功' : '乘车人创建成功')
    await router.push('/passenger')
  } catch (error) {
    if (![401, 503].includes(error.response?.status)) {
      message.error('保存结果未确认，请先查看乘车人列表再重试')
    }
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped></style>
