#
# Copyright (C) 2014 The Android-x86 Open Source Project
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Common packages for Android-x86 platform.

PRODUCT_PACKAGES += \
    com.android.future.usb.accessory \
    drmserver \
    gps.default \
    gps.huawei \
    rtk_hciattach \
    scp \
    sftp \
    ssh \
    sshd

PRODUCT_PACKAGES += \
    libwpa_client \
    hostapd \
    wificond \
    wpa_supplicant

PRODUCT_PACKAGES += \
    e2fsck \
    fsck.exfat \
    fsck.f2fs \
    mke2fs \
    make_f2fs \
    mkfs.exfat \
    resize2fs \
    tune2fs \

PRODUCT_PACKAGES += \
    btattach \
	btmon \
    hciconfig \
    hcitool \
    thermal-daemon

# Third party apps
PRODUCT_PACKAGES += \
    libnativebridge-headers \
    libnativeloader-headers \
    libandroidemu

PRODUCT_HOST_PACKAGES, += \
    libnativebridge \
    libnativeloader

# Debug tools
PRODUCT_PACKAGES_DEBUG := \
    avdtptest \
    avinfo \
    avtest \
    bneptest \
    btmgmt \
    btproxy \
    haltest \
    l2ping \
    l2test \
    mcaptest \
    rctest \

#
# Packages for AOSP-available stuff we use from the framework
#
PRODUCT_PACKAGES += \
    ip \
    tcpdump \
    libbt-vendor \
    iw \
    iw_vendor

# Neo Store - F-Droid client. Removed in favor of OpenShelf (TV-focused store
# built from GitHub releases). The app source under priv-app/NeoStore/ was
# removed as well; restore from git history if ever needed.
# PRODUCT_PACKAGES += NeoStore

# Open Shelf - Android TV app store (installs open-source TV apps from GitHub
# releases). Privileged system app, kept presigned (upstream developer key)
# so it can self-update with official release APKs.
PRODUCT_PACKAGES += OpenShelf

# usb.ids & pci.ids
PRODUCT_PACKAGES += usb.ids pci.ids

# wireless-regdb
PRODUCT_PACKAGES += regulatory.db regulatory.db.p7s


# Some additional CLI programs
PRODUCT_PACKAGES += tput dialog alsa-info.sh tree lspci dmidecode evtest efibootmgr ntfsresize fsck.ntfs

# VA-API stack namespaces (libva/gmmlib/iHD media driver, used by ffmpeg).
PRODUCT_SOONG_NAMESPACES += \
    hardware/intel/common/libva \
    hardware/intel/common/gmmlib \
    hardware/intel/common/media-driver

# Surface specific
ifeq ($(BOARD_IS_SURFACE_BUILD),true)
PRODUCT_PACKAGES += set_iptsd_device iptsd \
                    iptsd-find-hidraw \
                    iptsd-calibrate \
                    iptsd-check-device \
                    iptsd-dump \
                    iptsd-perf
endif

# For Recovery
## DHCP client
PRODUCT_PACKAGES += \
    x86_dhcpclient.recovery

# A collection of scripts at scripts/
PRODUCT_PACKAGES += blisspath boot-mode-selection.sh

## ATV
PRODUCT_PACKAGES += \
    DocumentsUI

# Root-filesystem DocumentsProvider: exposes "/" as an extra root in the TV
# picker so the whole device (incl. /data) can be browsed. Runs as system UID.
# Source: frameworks/base/packages/RootFsProvider
PRODUCT_PACKAGES += \
    RootFsProvider

# Native live installer (inert unless booted live from ISO).
# Excluded entirely when BOARD_NATIVE_INSTALLER=false (see BoardConfig.mk).
ifeq ($(BOARD_NATIVE_INSTALLER),true)
PRODUCT_PACKAGES += \
    NativeInstaller
endif

# Declare libtvsettings_vulkan.so public (nested system_ext layout)
PRODUCT_PACKAGES += \
    tvsettings_public_libraries_system_ext
