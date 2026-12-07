<script setup lang="ts">
import { computed, ref } from "vue";
import type { ChatMessage } from "../types/chat";
/**
 * defineProps:声明父组件传来的数据
 * 泛型写法<{message:ChatMessage}>让TS知道message有哪些字段
 */
const props = defineProps<{
  message: ChatMessage;
}>();
/**复制成功的提示状态 */
const copied = ref(false);
/**时间格式化：时间戳->14:05这种样子 */
const timeText = computed(() => {
  //toLocaleTimeString会按浏览器语言/时区格式化
  return new Date(props.message.createdAt).toLocaleTimeString("zh-CN", {
    hour: "2-digit",
    minute: "2-digit",
  });
});
/**
 * 复制回答
 * navigator.clipboard只在“安全上下文”可用：https或localhost
 * 所以本地开发能用，部署到http的服务器上会失败--上线必须配https
 */
async function copyContent() {
  try {
    await navigator.clipboard.writeText(props.message.content);
    copied.value = true;
    //1.2秒后恢复按钮文字
    setTimeout(() => (copied.value = false), 1200);
  } catch {
    //剪切板被浏览器拒绝(权限/非安全上下文)，静默失败即可
    copied.value = false;
  }
}
</script>

<template>
  <!--行容器：role作为class，方便给用户/AI不同布局-->
  <div class="row" :class="message.role">
    <!--头像：简单用文字，后面可以换成<img>-->
    <div class="avatar">{{ message.role === "user" ? "我" : "AI" }}</div>
    <div class="body">
      <!--气泡：error为true时加红色样式-->
      <div class="bubble" :class="{ error: message.error }">
        <!--{{  }}会自动做HTML转移，所以模型输出里带<script>也不会执行-->
        {{ message.content }}
      </div>
      <div class="meta">
        <span class="time">{{ timeText }}</span>
        <!--只有AI消息显示“复制”-->
        <button v-if="message.role === 'ai'" class="copy" @click="copyContent">
          {{ copied ? "已复制" : "复制" }}
        </button>
      </div>
    </div>
  </div>
</template>
<style scoped>
.row {
  display: flex;
  gap: 10px;
  margin-bottom: 18px;
  align-items: flex-start;
}
/*用户那行整体反转方向：头像到右边、气泡靠右 */
.row.user {
  flex-direction: row-reverse;
}
.avatar {
  flex: 0 0 34px; /*不参与伸缩，固定34px宽 */
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #fff;
  background: #57606a;
  user-select: none;
}
.row.user .avatar {
  background: #1f6fed;
}
.body {
  max-width: 76%;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
/*用户的气泡靠右对齐*/
.row.user .body {
  align-items: flex-end;
}
.bubble {
  padding: 10px 14px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid #d0d7de;
  line-height: 1.7;
  /*保留换行和空格：AI回答经常是多行、带列表*/
  white-space: pre-wrap;
  /*超长单词/链接强制换行，避免撑破容器*/
  overflow-wrap: anywhere;
}
.row.user .bubble {
  background: #1f6feb;
  border-color: #1f6feb;
  color: #fff;
}
.bubble.error {
  background: #fff5f5;
  border-color: #ffb3b3;
  color: #cf222e;
}
.meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: #8c959f;
}
.copy {
  border: none;
  background: transparent;
  color: #1f6feb;
  font-size: 12px;
  cursor: pointer;
  padding: 0;
}
.copy:hover {
  text-decoration: underline;
}
</style>
