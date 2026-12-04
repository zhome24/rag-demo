<script setup lang="ts">
// ref：响应式变量；computed 这里用不到，先不引
import { ref } from "vue";
//引入刚写好的接口函数
import { chat } from "./api/chat";

//输入框内容(v-model双向绑定)
const question = ref("住宿标准是多少");
//后端返回的答案
const answer = ref("");
//加载状态：请求中禁用按钮、显示“思考中”
const loading = ref(false);
//错误信息
const error = ref("");

/**
 * 提问
 * async/await 让异步代码看着像同步：等chat()返回再继续
 * try/catch/finally的标准用法：
 * try->正常流程
 * cathc->出错时（request.ts里reject的Error会在这里被捕获）
 * finally->无论成功失败都执行（关掉loading)
 */
async function ask() {
  //空输入直接返回，避免无意义请求
  if (!question.value.trim()) {
    error.value = "请输入问题";
    return;
  }
  loading.value = true;
  error.value = "";
  answer.value = "";
  try {
    answer.value = await chat(question.value);
  } catch (e) {
    //e的类型是unknown(TS严格模式),要判断后再取message
    error.value = e instanceof Error ? e.message : "未知错误";
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="page">
    <!--v-model:输入框和question变量双向同步-->
    <!--@keyup.enter:按回车也能发送，提升体验-->
    <input v-model="question" placeholder="输入你的问题" @keyup.enter="ask" />

    <!--:disabled前面的冒号表示“绑定表达式”而不是字符串“loading”-->
    <button :disabled="loading" @click="ask">
      {{ loading ? "思考中..." : "提问" }}
    </button>

    <!--v-if:条件渲染，answer为空时整个p不渲染-->
    <p v-if="answer" class="answer">回答：{{ answer }}</p>
    <p v-if="error" class="error">出错：{{ error }}</p>
  </div>
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 60px auto;
  padding: 0 16px;
}
input {
  width: 70%;
  padding: 8px 12px;
  font-size: 16px;
  border: 1px solid #d0d7de;
  border-radius: 6px;
}
button {
  margin-left: 8px;
  padding: 8px 16px;
  font-size: 16px;
  cursor: pointer;
  border: none;
  border-radius: 6px;
  background: #1f883d;
  color: #fff;
}
button:disabled {
  background: #8ccf9f;
  cursor: not-allowed;
}
.answer {
  margin-top: 24px;
  padding: 16px;
  background: #fff;
  border: 1px solid #d0d7de;
  border-radius: 6px;
  line-height: 1.7;
  /* 保留 AI 回答里的换行 */
  white-space: pre-wrap;
}

.error {
  margin-top: 16px;
  color: #cf222e;
}
</style>
