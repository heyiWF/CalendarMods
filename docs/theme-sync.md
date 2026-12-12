# CalendarMods Pro 主题目录

[CalendarMods-Backend](https://github.com/heyiWF/CalendarMods-Backend) 提供服务和配套发布工具。构建时添加 `-Pthemes.baseUrl=https://themes.example.org`，末尾不加斜杠。未配置时使用本地目录，已下载主题保持可用。

进入商店或点同步，从 /v1/catalog 获取完整快照。目录使用 ETag 和递增 revision，下架条目保留 ID 和版本。目录、安装包、个人顺序及收藏随原子索引提交。同步只改变推荐内容，单个主题点「应用」或「更新」才下载，已安装页可继续使用当前版本。预览未下载的素材时使用模板自带图片和字体。图片和字体按 /v1/assets/{sha256} 下载，校验长度、摘要、类型及解码结果后再切换。缺少资源、断网、版本倒退或模板改变都会保留原安装。

远程 ID 使用 remote.calendar. 前缀。包 v1/v2 继续兼容。v3 在 defaults 中允许 page_animation（默认 true）、interactive（默认 false），四个通胜模板还可设置 festive（默认 true）。未覆盖的选项跟随作者更新，个人选择优先。新增选项需同时更新 ThemeContract、ThemeManifest、ThemeStyleStore、渲染器、后端 contract.py 和样例测试。目录格式版本与包版本独立。服务不会下发可执行代码，也不上传个人设置。

`app/src/test/resources/calendarmods-catalog.json` 来自后端两个示例的实际响应。发布格式变动时重新导出并执行 testDebugUnitTest 和设备 store、contract 验收。
