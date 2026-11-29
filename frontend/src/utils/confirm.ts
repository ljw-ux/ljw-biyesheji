import { ElMessageBox } from 'element-plus'

/** 确认对话框：用户取消时返回 false（而不是抛出未捕获的 promise 异常） */
export function confirmBox(message: string, title = '提示', options?: Record<string, unknown>): Promise<boolean> {
  return ElMessageBox.confirm(message, title, options)
    .then(() => true)
    .catch(() => false)
}
