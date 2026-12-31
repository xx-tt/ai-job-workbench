/**
 * 轻量页面内事件总线。
 *
 * 工作台是单页长滚动布局：简历库区块与 W2/W3/W5、投递看板等区块同时挂载、
 * 常驻内存，切区块不会重新 onMounted。因此简历库发生增删改后，
 * 其他区块的简历下拉/列表不会自动更新——这里用事件广播来同步。
 */
type Callback = () => void

const listeners = new Set<Callback>()

/** 简历库有任何新增（入库）、修改（编辑改名/内容）、删除后调用 */
export const notifyResumeChanged = () => {
  listeners.forEach((cb) => {
    try {
      cb()
    } catch {
      // 单个订阅者出错不影响其他区块刷新
    }
  })
}

/** 订阅简历变更事件，返回取消订阅函数（供 onBeforeUnmount 清理） */
export const onResumeChanged = (cb: Callback) => {
  listeners.add(cb)
  return () => {
    listeners.delete(cb)
  }
}
