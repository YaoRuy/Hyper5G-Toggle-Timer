[ "$ARCH" = "arm64" ] || abort "ARM64 required"
[ "$API" -ge 33 ] || abort "Android 13 or newer required"
ui_print "Experimental SystemUI module. Enable Zygisk before reboot."


