<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from "vue";
/**
 * withDefaults:给可选props指定默认值
 * 不写withDefaults的话，可选props在模板里可能是undefined，类型上很别扭
 */
const props = withDefaults(
  defineProps<{
    /**是否禁用（请求进行中） */
    disabled?: boolean;
    /**占位提示文字 */
    placeholder?: string;
  }>(),
  {
    disabled: false,
    placeholder: "输入你的问题...(Enter发送,Shift+Enter换行)",
  },
);
/**
 * defineEmits:声明本组件会向外“发射”哪些事件
 * 父组件用@send="..."接受，参数类型是这里的string
 */
const emit = defineEmits<{
  (e: "send", text: string): void;
}>();
const text = ref("");
const textareaRef = ref<HTMLTextAreaElement | null>(null);

/**让文本框高度跟随内容增长(最多160px,超过就滚动) */
function autoResize() {
  const el = textareaRef.value;
  if (!el) return;
  el.style.height = "auto"; //先复位，否则scrollHeight只会变大不会变小
  el.style.height = `${Math.min(el.scrollHeight, 160)}px`;
}
/**发送 */
function submit() {
  const value = text.value.trim();
  //空内容或正在请求中，直接忽略
  if (!value || props.disabled) return;
  emit("send", value); //把内容抛给父组件处理
  text.value = ""; //清空输入框
  //清空后高度要跟着复位，但DOM还没更新完，所以等下一帧
  nextTick(autoResize);
}
/**
 * 回车发送、Shift+回车换行
 * e.isComposing:中文输入法正在组词时（比如打“zhufang”还没选字）
 * 此时回车时“选词”，不是“发送”，不加这个判断用拼音打字的人会发出去一堆拼音--这是中文项目必踩的坑
 */
function onKeydown(e: KeyboardEvent) {
  if (e.key !== "Enter") return;
  if (e.shiftKey) return; //Shift+Enter交给浏览器默认行为（换行）
  if (e.isComposing) return; //输入法组词中，不发送
  e.preventDefault(); //组织默认的换行
  submit();
}

//输入内容变化时调整高度（粘贴长文本也能正确撑开）
watch(text, () => nextTick(autoResize));
//组件挂载后初始化一次高度
onMounted(autoResize);
</script>

<template>
  <div class="input-bar">
    <textarea
      ref="textareaRef"
      v-model="text"
      rows="1"
      :disabled="disabled"
      :placeholder="placeholder"
      @keydown="onKeydown"
    ></textarea>
    <!--内容为空或请求中，按钮禁用-->
    <button :disabled="disabled || !text.trim()" @click="submit">
      {{ disabled ? "思考中..." : "发送" }}
    </button>
  </div>
</template>
<style scoped>
.input-bar {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid #d0d7de;
  background: #fff;
}
textarea {
  flex: 1;
  resize: none; /*禁止用户手动拖拽改变大小*/
  padding: 10px 12px;
  font-size: 15px;
  line-height: 1.5;
  border: 1px solid #d0d7de;
  border-radius: 8px;
  outline: none;
  /*让scrollHeight计算包含padding，否则高度会差几个像素*/
  box-sizing: border-box;
}
textarea:focus {
  border-color: #1f6feb;
  box-shadow: 0 0 0 3px rgba(31, 111, 235, 0.15);
}
button {
  align-self: flex-end;
  padding: 10px 20px;
  border: none;
  border-radius: 8px;
  background: #1f883d;
  color: #fff;
  font-size: 15px;
  cursor: pointer;
  white-space: nowrap;
}
button:disabled {
  background: #8ccf9f;
  cursor: not-allowed;
}
</style>
