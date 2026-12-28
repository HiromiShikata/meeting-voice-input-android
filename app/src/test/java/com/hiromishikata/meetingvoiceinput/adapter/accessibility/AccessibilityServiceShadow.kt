package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@Implements(AccessibilityService::class)
class AccessibilityServiceShadow {
    private var serviceInfo = AccessibilityServiceInfo()

    @Implementation
    fun getServiceInfo(): AccessibilityServiceInfo = serviceInfo

    @Implementation
    fun setServiceInfo(serviceInfo: AccessibilityServiceInfo) {
        this.serviceInfo = serviceInfo
    }
}
