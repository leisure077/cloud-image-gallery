# 智能云图库（cloud-image-gallery）

基于 Vue 3 + Spring Boot + COS + WebSocket 的企业级智能云图库平台，包含公共图库、私有空间、团队空间与图片协同编辑能力。

## 功能概览

### 第一阶段：公共图库平台

- 用户模块：注册、登录、注销、全局权限校验、用户管理
- 图片模块：图片上传创建、信息编辑、图片管理、列表检索、图片详情、下载
- 用户传图：用户上传审核、URL 导入、批量抓取创建
- 图片优化：多级缓存（Redis + Caffeine）、上传压缩、缩略图、图片清理

### 第二阶段：用户私有图库

- 空间模块：开通私有空间、空间权限控制、空间级别与限额、空间管理
- 图片扩展：基础属性搜索、以图搜图、颜色搜索、链接/扫码分享、批量改名与批量编辑
- 图片编辑：裁剪旋转缩放、AI 扩图
- 图库分析：资源使用、分类、标签、大小、上传行为、空间排行

### 第三阶段：团队共享图库

- 团队空间：创建团队空间、成员邀请与管理、成员权限控制（Sa-Token RBAC）
- 数据分片：ShardingSphere 按 spaceId 动态分表
- 协同编辑：WebSocket 多端实时协同 + Disruptor 无锁队列削峰
- 架构演进：DDD 分层重构版本（`cloud-image-gallery-backend-ddd`）

## 技术选型

后端

- Spring Boot 2.7 + MyBatis-Plus + MySQL + Redis
- Sa-Token 权限控制、Caffeine 本地缓存、ShardingSphere 分库分表
- COS 对象存储、Jsoup 抓取、Disruptor、WebSocket、阿里云 AI 扩图

前端

- Vue 3 + TypeScript + Vite + Ant Design Vue + Pinia + Axios
- ECharts 数据可视化、vue-cropper 图片编辑、OpenAPI 自动生成请求代码

## 目录结构

```
cloud-image-gallery/
├── cloud-image-gallery-backend/        # 后端（Spring Boot 单体分层）
│   ├── sql/create_table.sql            # 建库建表脚本
│   ├── httpTest/                       # HTTP 接口测试集合
│   └── src/main/java/com/leisure/gallery/
│       ├── controller/ service/ mapper/ model/
│       ├── manager/     # COS、上传模板、分片算法、空间权限、WebSocket
│       ├── api/         # 以图搜图、AI 扩图等外部 API 封装
│       └── aop/ annotation/ config/ common/ exception/ utils/
├── cloud-image-gallery-backend-ddd/    # 后端 DDD 重构版
│   └── src/main/java/com/leisure/gallery/
│       ├── interfaces/      # controller、dto、vo、assembler
│       ├── application/     # 应用服务编排
│       ├── domain/          # user / picture / space 领域模型与领域服务
│       ├── infrastructure/  # 持久化、外部 API、配置、通用设施
│       └── shared/          # 权限、分片、WebSocket 共享能力
└── cloud-image-gallery-frontend/       # 前端
    └── src/{pages,components,layouts,api,stores,router,utils}
```

## 本地运行

前置：JDK 8 或 11（17+ 与 ShardingSphere 5.2 + Spring Boot 2.7 存在兼容问题）、Maven 3.8+、Node 18+、MySQL 8、Redis。

1. 建库：执行 `cloud-image-gallery-backend/sql/create_table.sql`（库名 `cloud_image_gallery`）
2. 配置：在 `cloud-image-gallery-backend/src/main/resources/` 下新建 `application-local.yml`（已被 .gitignore 忽略），填写数据源、Redis、`cos.client.*`、`aliYunAi.apiKey`
3. 启动后端：

   ```bash
   cd cloud-image-gallery-backend
   mvn -B -Dspring-boot.run.profiles=local spring-boot:run
   ```

   接口文档 http://localhost:8123/api/doc.html

4. 启动前端：

   ```bash
   cd cloud-image-gallery-frontend
   npm install
   npm run dev
   ```

   访问 http://localhost:5173

5. 管理员账号：页面注册后执行 `update user set userRole='admin' where userAccount='你的账号';`

## 已扩展的自定义功能

- Ant Design Vue 组件全局中文本地化
- 用户兑换会员（`vipCode` / `vipNumber` / `vipExpireTime` 字段 + 兑换页面）

## 后续可扩展方向

- 分片上传、秒传（MD5 查重）、断点续传
- CDN 加速与前端懒加载
- 冷热数据分离的图片降频存储
- 图片内容安全审核
