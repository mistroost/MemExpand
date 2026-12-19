package com.memexpand.full

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class AdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "取消激活后：卸载保护将关闭，桌面可直接卸载本应用；本应用也将无法继续扫描和管理存储空间。确定要取消激活吗？"
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, AdminReceiver::class.java)

        fun isActive(context: Context): Boolean {
            return try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                dpm.isAdminActive(componentName(context))
            } catch (e: Exception) {
                false
            }
        }

        /** Remove our own admin rights (allowed for the admin app itself). */
        fun deactivate(context: Context): Boolean {
            return try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                dpm.removeActiveAdmin(componentName(context))
                true
            } catch (e: Exception) {
                false
            }
        }
    }
}