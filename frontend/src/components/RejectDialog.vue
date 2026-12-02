<template>
  <el-dialog v-model="visible" title="驳回词条" width="460px" @opened="rejectForm?.clearValidate()">
    <el-form ref="rejectForm" :model="rejection" :rules="rejectRules" label-position="top" @submit.prevent="submitReject">
      <el-form-item :label="`驳回原因 · ${rejection.title}`" prop="reason">
        <el-input v-model="rejection.reason" type="textarea" :rows="4" maxlength="500" show-word-limit />
      </el-form-item>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="danger" native-type="submit" :loading="loading">确认驳回</el-button>
    </el-form>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue';
import { requiredText } from '@/utils/validation';

const props = defineProps({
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
