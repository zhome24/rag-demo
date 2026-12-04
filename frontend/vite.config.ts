//Vue官方插件：让Vite能编译.vue文件
import vue from "@vitejs/plugin-vue";
//defineConfig:Vite的配置辅助函数，只提供类型提示，不影响运行
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [vue()],
  server: {
    //开发服务器端口，默认5173;写死避免和别的项目撞
    port: 5173,

    //代理：把匹配到的请求转发给后端
    proxy: {
      //'/api'是"前缀匹配":/api/chat、/api/xxx都会被转发
      "/api": {
        //目标服务器（你的Spring Boot)
        target: "http://localhost:8080",

        //把请求头里的Host改成target的host
        //有些后端/网关会检验Host，不开这个可能返回404或421
        changeOrigin: true,

        //不改写路径：前端请求/api/chat->后端也是/api/chat
        //如果你的后端接口没有/api前缀，才需要rewrite去掉它
        //rewrite:(path)=>path.replace(/^\/api/,'')
      },
    },
  },
});
