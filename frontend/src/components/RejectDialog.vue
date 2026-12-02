<template>
  <el-dialog v-model="visible" :title="title || (rejection.baseVersion ? '驳回词条修订' : '驳回词条')" width="460px" @opened="rejectForm?.clearValidate()">
    <el-form ref="rejectForm" :model="rejection" :rules="rejectRules" label-position="top" @submit.prevent="submitReject">
      <p v-if="rejection.baseVersion" class="review-impact">驳回后，公开页继续展示当前已发布版本。</p>
      <div v-if="!title" class="row-actions">
        <el-button v-for="reason in reasons" :key="reason" size="small" @click="rejection.reason = reason">{{ reason }}</el-button>
      </div>
      <el-form-item :label="`${rejection.username ? '撤销原因' : '驳回原因'} · ${rejection.title}`" prop="reason">
        <el-input v-model="rejection.reason" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="danger" native-type="submit" :loading="loading">{{ rejection.username ? '确认撤销' : '确认驳回' }}</el-button>
    </el-form>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue';
import { requiredText } from '@/utils/validation';

const props = defineProps({
  title: { type: String, default: '' },
  modelValue: {
    type: Boolean,
    required: true
  },
  rejection: {
    type: Object,
    required: true
  },
  loading: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits(['update:modelValue', 'confirm']);

const reasons = ['表述不够客观', '缺少参考来源', '摘要或格式需调整'];
const rejectForm = ref(null);
const rejectRules = { reason: requiredText('驳回原因', 500) };

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
});

function submitReject() {
  emit('confirm', rejectForm.value);
}
</script>
