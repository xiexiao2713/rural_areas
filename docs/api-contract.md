# rural_areas 接口契约

对照 pc 原系统（`goods_wisdom_pc`）实现，保持功能与响应结构等价。与 pc 的差异集中在三处，均已在本文件明确标注。

## 1. 全局约定

### 1.1 路径前缀
所有接口统一以 `/api` 开头。pc 只有用户模块带 `/api`（`/api/user/login`），其余模块裸路径（`/project/getProjectList`），本系统统一加前缀。

### 1.2 响应信封
沿用 pc 前端 axios 包装层的严格判断 `res.errorCode === '0'`，`errorCode` 必须是**字符串**：

```json
{ "errorCode": "0", "message": "", "success": true, "data": {} }
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| errorCode | string | `"0"` 成功；`"1"` 业务失败；`"401"` 未登录；`"500"` 服务端异常 |
| message | string | 失败原因，成功时为 `""`。pc 只读 `message`，不读 `errorMsg` |
| success | boolean | 与 errorCode 一致，pc 的 `/api/user/*` 与增删改分支判断此字段 |
| data | any | 业务载荷 |

分页载荷统一为：

```json
{ "dataList": [], "total": 0 }
```

### 1.3 鉴权
pc 前端预留了 `token` 请求头但从未签发（`sessionStorage.getItem('token')` 恒为空，且请求拦截器把 `withCredentials` 强制改为 `false`），实际等于无鉴权。**本系统补上真实 JWT**：

- `POST /api/user/login` 成功返回 `data.token`，前端存 `sessionStorage` 并在后续请求带 `token: <jwt>` 头（也接受 `Authorization: Bearer <jwt>`）。
- 票据过期或非法返回 `errorCode: "401"`，前端拦截器统一跳登录页。
- 免鉴权路径：`/api/user/login`、`/file/download`。

密码存储用 BCrypt，不再像 pc 那样把密码明文写进 `localStorage`。

### 1.4 字段命名修正
pc 中存在拼写错误与同义字段混用，本系统统一。前端与后端都按新名，**不保留旧名兼容**（当前无其他消费方）。

| pc 原名 | 本系统 | 出现位置 |
| --- | --- | --- |
| `proId` / `projectId` 混用 | 统一 `projectId` | 标段、通知单、资料的查询参数与请求体 |
| `tendersId` | `tenderId` | 同上 |
| `tiltle`（拼写错误） | `title` | 现场影音、标段资料 |
| `tanderProjectTypeList`（拼写错误） | `tenderList` | 项目区详情下挂标段 |
| `desc`（MySQL 保留字） | JSON 用 `description`，列名 `description` | 工程量 |
| `/api/user/getPages `（路径尾部空格） | `/api/user/getPages` | 用户列表 |
| `projectType/uploadPositionIcon`（缺前导斜杠） | `/api/projectType/uploadPositionIcon` | 定位图标上传 |

### 1.5 时间字段
统一 `gmtCreate` / `gmtModified`，格式 `yyyy-MM-dd HH:mm:ss`，时区 Asia/Shanghai。列表按日期过滤时入参名统一 `date`，格式 `yyyy-MM-dd`。

## 2. 模块与接口

### 2.1 用户 `UserManage`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| POST | `/api/user/login` | `{mobile, password}` | `{token, id, username, mobile, roleId, roleName, projectId, tenderId}` |
| POST | `/api/user/getPages` | `{keyword, pageNum, pageSize}` | 分页，行：`{id, username, mobile, roleId, roleName, projectId, projectName, tenderId, tenderName}` |
| POST | `/api/user/create` | `{username, mobile, password?, roleId, projectId, tenderId}` | `null` |
| POST | `/api/user/update` | `{id, username, mobile, roleId, projectId, tenderId}` | `null` |
| POST | `/api/user/resetPassword` | `{id, password}` | `null` |
| POST | `/api/user/delete` | `{id}` | `null` |
| POST | `/api/user/getRole` | 无 | `{"1":"超级管理员","2":"业主","3":"施工单位","4":"监理"}` |

`mobile` 为登录账号，支持手机号或自定义账号（最多 64 字符），保留字段名以兼容既有接口。

pc 用 `/api/user/update` 同时承担改资料和重置密码（靠有无 `password` 区分），本系统拆成 `resetPassword`。
pc 的删除是 `/api/user/delete/${id}` 路径参数，本系统改为请求体 `{id}`。

**角色与权限**（`sys_role.id` 固定语义）：

| roleId | 角色 | 可见范围 | 修改权限 | 用户管理 |
| --- | --- | --- | --- | --- |
| 1 | 超级管理员 | 全部 | 可修改 | 可（含设置超管） |
| 2 | 业主 | 全部 | 可修改 | 可（不可设置超管） |
| 3 | 施工单位 | 仅本人绑定标段 | 仅本人标段可修改 | 否 |
| 4 | 监理 | 全部 | 只读（所有写请求被入口拦截） | 否 |

超管/业主/监理无需绑定项目区；施工单位必须绑定标段。用户管理仅超管与业主可操作。

### 2.2 项目区 `project`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/project/getProjectList` | 无 | `[{id, projectName}]` |
| GET | `/api/project/getBackendProjectIndex` | `{projectId?, tenderId?}` | `[{id, projectName, standards, title, company, leader, phone, tenderList:[{id, tenderName, company, leader, phone, standards, title, description, projectTypeList:[{id, name, standards, description, quantity, contractPrice, type, typeName, dimension, longitude, environmentImageList, drawingImageList}]}]}]` |
| POST | `/api/project/add` | `{projectName}` | `null` |
| POST | `/api/project/update` | `{id, projectName}` | `null` |
| POST | `/api/project/delete` | `{id}` | `null` |

层级为 项目区 → 标段 → 工程量 三级，`getBackendProjectIndex` 一次返回整棵树供工程量管理页渲染。

### 2.3 标段 `tender`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/tender/getTendersList` | `{projectId?}` | `[{id, tenderName, projectId, company, leader, phone, standards, title, description, projectTypeList}]` |
| POST | `/api/tender/add` | `{tenderName, projectId, company, leader, phone, description}` | `null` |
| POST | `/api/tender/update` | `{id, tenderName, projectId, company, leader, phone, description}` | `null` |
| POST | `/api/tender/delete` | `{id}` | `null` |

界面字段：`leader` 显示为“项目经理”，`phone` 显示为“项目经理电话”，`description` 显示为“标段描述”；描述落库复用 `tender.title` 列，无需新增数据库列。

### 2.4 工程量 `projectType`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/projectType/getAllProjectType` | 无 | `{"WELL":"井","ROAD":"路","BRIDGE":"桥","DAM":"坝","POOL":"塘","GREEN":"绿化","ELEC":"电","SMART":"智能","OTHER":"其他"}` |
| GET | `/api/projectType/getByTenderId` | `{tenderId}` | `[{id, type, typeName, name, standards, quantity, contractPrice, description, dimension, longitude, environmentImageList, drawingImageList}]` |
| POST | `/api/projectType/add` | `{type, name, standards, quantity, contractPrice, description, dimension, longitude, tenderId, projectId}` | 新增工程量 id |
| POST | `/api/projectType/update` | 同上 + `{id}` | `null` |
| POST | `/api/projectType/delete` | `{id}` | `null` |
| GET | `/api/projectType/getPositionIconList` | `{projectId?, tenderId?, type?}` | `[{id, projectName, tendersVoList:[{tenderId, tenderName, projectTypePositionList:[{id, name, standards, type, dimension, longitude, roadIconList:[fileName]}]}]}]` |
| POST | `/api/projectType/uploadPositionIcon` | multipart：`files` + `{projectId, tenderId, proTypeId, typeName, type}` | `null` |
| POST | `/api/projectType/uploadImages` | multipart：`files` + `{proTypeId, category:'environment'\|'drawing'}` | `null` |
| POST | `/api/projectType/deleteImage` | `{proTypeId, category:'environment'\|'drawing', fileName}` | `null` |

新增/编辑表单按工程类型显示不同字段：坝=名称+合同规格(米)；路=名称+合同规格(路宽,米)+工程量；桥=名称+桥宽(米)+桥长(米)；井/塘/绿化/其他=仅名称。所有类型均可填写经纬度（`dimension` 为经度、`longitude` 为纬度，沿用旧系统列名，均为选填字符串），并可上传多张环境图片与图纸图片，附件落在 `file_attachment`，业务类型分别为 `project_type_environment` / `project_type_drawing`，无需新增数据库列。

pc 的 `/projectType/update` 把整行数据混进 FormData 一起提交，本系统只接收表单自身字段，多余的行数据不再回传。
上传接口的文件部件统一用**同名多部件 `files`**（不是 `files[]`，也不是 pc 的 `file0..fileN` / `file1..fileN`），后端对应 `@RequestParam("files") MultipartFile[] files`。

### 2.5 工程进度 `progress`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/progress/getTenderProgressList` | `{projectId, tenderId, type}` | `[{name, type, projectTypes:[{projectName, tenderName, name, standards, type, typeName, detailProcess:{id, proTypeId, items:[{key, label, dayNum, totalNum, unit}]}}]}]` |
| POST | `/api/progress/update` | `{proTypeId, items:[{key, dayNum, totalNum}]}` | `null` |
| GET | `/api/progress/getProcessItems` | `{type}` | `{processName, items:[{key, label, unit}]}` |

pc 把 9 类工程的进度项硬编码在前端，且提交时拼成 `{projectTypeEnum, wellProcess:{boreholeNew, boreholeOld, ...}}` 这种动态 key 结构。本系统把进度项字典移到服务端（`getProcessItems` + `ProcessItemDict`），提交体改为固定的 `items` 数组，前端按字典动态渲染。

进度项字典（与 pc 一致，`key` 即原 `newKey` 去掉 `New` 后缀）：

| type | 进度项 |
| --- | --- |
| WELL 井 | borehole 钻井、tubing 井管、wellbay 井台、pump 水泵、ditch 挖沟、dischargingTube 管道敷设、watergap 隐形出水口 |
| ROAD 路 | brace 清基、packing 垫层、roadbed 路面、end 收尾 |
| BRIDGE 桥 | excavation 基坑、packing 垫层、pier 桥墩、abutment 台帽、deck 桥面、end 收尾 |
| DAM 坝 | excavation 开挖、base 浇筑、dambody 坝体、revetment 护坡、stepLadder 步梯、desilt 清淤 |
| POOL 塘 | start 开挖、watergap 进出水口、stepLadder 步梯、fence 围栏、end 收尾 |
| GREEN 绿化 | ligustrumLucidum 大叶女贞、willow 柳树、end 收尾 |
| ELEC 电 | pole 线杆、ditch 挖沟、layCable 铺设电缆、transformer 变压器、end 收尾 |
| SMART 智能 | jb 井堡、device 设备、end 收尾 |
| OTHER 其他 | curr 进度 |

`dayNum` 为昨日新增进度，`totalNum` 为累计进度，对应 pc 的 `xNew` / `xOld`。保存时服务端将 `dayNum` 累加到已有累计值，并校验累计值不超过 100；请求中的 `totalNum` 仅用于展示兼容，不作为覆盖值。

### 2.6 日进度报告 `dailypaper`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/dailypaper/getDailyPaperList` | `{date, projectId, tenderId, pageNum, pageSize}` | 分页，行：`{id, gmtCreate, projectName, tenderName, content}` |

pc 该模块只读，本系统同样只读。

### 2.7 通知单 `notice`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/notice/getAllNoticeType` | 无 | `["开工通知", ...]`，前端自行前置"全部" |
| GET | `/api/notice/listNotice` | `{projectId, tenderId, type, pageNum, pageSize}` | 分页，行：`{id, num, projectName, tenderName, type, proTypeName, content, fileNameList:[fileName]}` |
| POST | `/api/notice/delete` | `{id}` | `null` |
| GET | `/file/download` | `?fileName=` | 二进制流，`Content-Type` 按文件类型 |

pc 的通知单只有查看和删除，数据由移动端写入。pc 的图片地址是硬编码的 `http://<server>/notice/downloadFile?fileName=`，本系统统一为 `/file/download`，前端通过 `VITE_API_BASE` 拼接，不再写死 IP。

### 2.8 现场影音 `video`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/video/listVideoData` | `{date, type, pageNum, pageSize}` | 分页，行：`{id, gmtCreate, title, type, remark, fileNameList}` |
| POST | `/api/video/add` | multipart：`files` + `{title, type, remark}` | `null` |
| POST | `/api/video/delete` | `{id}` | `null` |

`type` 表示“是否app端渲染”，单选固定两项：`是`、`否`（复用原 type 列，历史数据已统一迁移为“否”）。
pc 的文件字段名是 1 基的 `file1..fileN`，本系统统一为同名多部件 `files`。

### 2.9 标段资料 `tenderData`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/tenderData/listTenderData` | `{date, projectId, tenderId, type, pageNum, pageSize}` | 分页，行：`{id, gmtCreate, title, type, remark, projectName, tenderName, fileNameList}` |
| POST | `/api/tenderData/add` | multipart：`files` + `{title, projectId, tenderId, type, remark}` | `null` |
| POST | `/api/tenderData/delete` | `{id}` | `null` |

类型固定五项：`开工资料`、`过程资料`、`竣工资料`、`付款资料`、`验收资料`。

### 2.10 总览驾驶舱 `dashboard`（智慧高标数字指挥中心）
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/dashboard/overview` | 无 | `{projectCount, tenderCount, quantityCount, avgProgress, projectProgress, tenderProgress, typeDistribution, recentActivities, todos}` |

该路径不在免鉴权列表，需带 `token` / `Authorization: Bearer <jwt>`。所有统计都按 `ScopeFilter` 收窄：非超管只看自己绑定的项目区/标段，超管看全部。

返回 `data` 结构：

```json
{
  "projectCount": 3,
  "tenderCount": 8,
  "quantityCount": 24,
  "avgProgress": 62,
  "projectProgress": [
    { "projectId": 1, "projectName": "示范项目区", "progress": 85, "quantityCount": 12 }
  ],
  "tenderProgress": [
    { "tenderId": 1, "tenderName": "一标段", "progress": 85, "quantityCount": 6 }
  ],
  "typeDistribution": [
    { "type": "ROAD", "typeName": "路", "count": 5 }
  ],
  "recentActivities": [
    {
      "id": 12,
      "title": "提交施工日报：今日完成路面铺设",
      "time": "2026-11-27 09:30:00",
      "source": "日报",
      "projectName": "示范项目区",
      "tenderName": "一标段"
    }
  ],
  "todos": [
    { "id": 1, "title": "待处理通知单", "description": "查看当前范围内的通知单", "targetView": "notice", "count": 4 }
  ]
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| projectCount | number | 可见项目区数量 |
| tenderCount | number | 可见标段数量 |
| quantityCount | number | 可见工程量数量 |
| avgProgress | number | 全部可见进度明细 `total_num` 的平均值，0-100 整数，无数据为 0 |
| projectProgress | array | 各项目区进度，`{projectId, projectName, progress, quantityCount}`，按 `progress` 降序；`progress` 为该项目区下进度明细累计值的平均 |
| tenderProgress | array | 标段维度进度排行，`{tenderId, tenderName, progress, quantityCount}`，按 `progress` 降序；界面以标段为最高维度时展示此字段 |
| typeDistribution | array | 工程类型分布，`{type, typeName, count}`，按 `count` 降序；`typeName` 取 `ProcessItemDict.typeNameOf` |
| recentActivities | array | 最近 8 条动态，取 `daily_paper` / `notice` / `video` / `project_process` 的 `gmt_create` 合并后按时间倒序；`source` 取值 `日报` / `通知` / `影音` / `进度`，`projectName` / `tenderName` 无归属时（现场影音）为 `null` |
| todos | array | 待办事项，至少 4 项：`notice` 通知单数、`progress` 未填报进度工程量数（`project_process` 无记录）、`docs` 标段资料数、`users` 停用用户数；`targetView` 供前端跳转 |

### 2.11 规范政策文件 `policyDocument`
| 方法 | 路径 | 请求 | data |
| --- | --- | --- | --- |
| GET | `/api/policyDocument/listPolicyDocumentData` | `{type?, keyword?, pageNum, pageSize}` | 分页，行：`{id, gmtCreate, fileName, type, fileNameList}` |
| POST | `/api/policyDocument/add` | multipart：`files` + `{fileName, type}` | `null` |
| POST | `/api/policyDocument/delete` | `{id}` | `null` |

全局数据，不挂项目/标段。`type` 为上传时必选的类型字段，固定取值：`标段规范`、`政策`；附件可多个，复用 `file_attachment`，`business_type=policy_document`。

## 3. 数据模型

```
project 项目区
 └─ tender 标段 (project_id)
     └─ project_type 工程量 (tender_id, project_id, type)
         ├─ project_process 进度明细 (pro_type_id, item_key)
         └─ file_attachment 定位图标 (business_type=project_type_icon)
     ├─ notice 通知单 (project_id, tender_id, pro_type_id) ─ file_attachment
     ├─ tender_data 标段资料 (project_id, tender_id) ─ file_attachment
     └─ daily_paper 日报 (project_id, tender_id)
video 现场影音（全局，不挂项目）─ file_attachment
policy_document 规范政策文件（全局，不挂项目）─ file_attachment
sys_user ─ project_id / tender_id，role_id=1 为超管
```

表结构见 `src/main/resources/db/schema.sql`。

## 4. 数据范围

非超管用户只能看到自己绑定项目区（及标段）下的数据。`getBackendProjectIndex`、`getTendersList`、各列表接口需按 `CurrentUser` 的 `projectId` / `tenderId` 过滤；`projectId=1` 的默认值行为（pc 工程进度页在项目区为空时默认取 1）不保留，改为必传。
