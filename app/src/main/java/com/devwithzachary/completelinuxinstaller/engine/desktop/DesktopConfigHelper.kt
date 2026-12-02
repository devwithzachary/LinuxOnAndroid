package com.devwithzachary.completelinuxinstaller.engine.desktop

import java.io.File

object DesktopConfigHelper {

    const val DEFAULT_PULSE_AUDIO_PORT = 4713

    fun buildStandardXstartupScript(): String {
        return """
            #!/bin/sh
            # loa-xstartup-v4
            export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/usr/lib/xfce4/xfconf:/usr/lib64/xfce4/xfconf:/usr/libexec/xfce4/xfconf:${'$'}PATH"
            unset SESSION_MANAGER
            unset DBUS_SESSION_BUS_ADDRESS
            if [ -z "${'$'}XDG_RUNTIME_DIR" ] || [ "${'$'}XDG_RUNTIME_DIR" = "/tmp" ]; then
                _LOA_RT="/tmp/runtime-${'$'}{USER:-root}"
                mkdir -p "${'$'}_LOA_RT" 2>/dev/null || true
                chmod 700 "${'$'}_LOA_RT" 2>/dev/null || true
                export XDG_RUNTIME_DIR="${'$'}_LOA_RT"
            fi
            _LOA_DE="${'$'}{LOA_DESKTOP_ENV:-xfce}"
            _LOA_LAYOUT="${'$'}{LOA_LAYOUT_PRESET:-desktop}"
            case "${'$'}_LOA_LAYOUT" in
                phone)
                    _LOA_DPI=120
                    _LOA_PANEL_SIZE=38
                    _LOA_PANEL_ICON=24
                    _LOA_DOCK_SIZE=56
                    _LOA_DESK_ICON=56
                    _LOA_FONT_PT=12
                    _LOA_GTK_FONT="Sans 12"
                    _LOA_TITLE_FONT="Sans Bold 11"
                    ;;
                tablet)
                    _LOA_DPI=108
                    _LOA_PANEL_SIZE=32
                    _LOA_PANEL_ICON=20
                    _LOA_DOCK_SIZE=50
                    _LOA_DESK_ICON=48
                    _LOA_FONT_PT=11
                    _LOA_GTK_FONT="Sans 11"
                    _LOA_TITLE_FONT="Sans Bold 10"
                    ;;
                hidpi)
                    _LOA_DPI=144
                    _LOA_PANEL_SIZE=32
                    _LOA_PANEL_ICON=20
                    _LOA_DOCK_SIZE=48
                    _LOA_DESK_ICON=48
                    _LOA_FONT_PT=11
                    _LOA_GTK_FONT="Sans 11"
                    _LOA_TITLE_FONT="Sans Bold 10"
                    ;;
                *)
                    _LOA_DPI=96
                    _LOA_PANEL_SIZE=26
                    _LOA_PANEL_ICON=16
                    _LOA_DOCK_SIZE=44
                    _LOA_DESK_ICON=42
                    _LOA_FONT_PT=10
                    _LOA_GTK_FONT="Sans 10"
                    _LOA_TITLE_FONT="Sans Bold 9"
                    ;;
            esac
            export XDG_SESSION_TYPE=x11
            export XDG_CURRENT_DESKTOP=XFCE
            export DESKTOP_SESSION=xfce
            export NO_AT_BRIDGE=1
            export GDK_BACKEND=x11
            export QT_FONT_DPI="${'$'}_LOA_DPI"
            export GTK_OVERLAY_SCROLLING=0
            export GTK_A11Y=none
            export GIO_USE_VFS=local
            export GVFS_DISABLE_FUSE=1
            export GTK_USE_PORTAL=0
            export GLYCIN_DISABLE_SANDBOX=1
            export GLYCIN_ENABLE_SANDBOX=0
            export GLYCIN_SANDBOX=disable
            export LIBGL_ALWAYS_SOFTWARE=1
            [ -r "${'$'}HOME/.Xresources" ] && xrdb "${'$'}HOME/.Xresources" 2>/dev/null || true

            if command -v dbus-launch >/dev/null 2>&1; then
                eval ${'$'}(dbus-launch --sh-syntax)
            fi

            if [ "${'$'}_LOA_DE" = "xfce" ]; then
                if command -v xfconfd >/dev/null 2>&1; then
                    xfconfd &
                elif [ -x /usr/lib64/xfce4/xfconf/xfconfd ]; then
                    /usr/lib64/xfce4/xfconf/xfconfd &
                elif [ -x /usr/lib/xfce4/xfconf/xfconfd ]; then
                    /usr/lib/xfce4/xfconf/xfconfd &
                elif [ -x /usr/libexec/xfce4/xfconf/xfconfd ]; then
                    /usr/libexec/xfce4/xfconf/xfconfd &
                fi
            fi

            xsetroot -solid "#1e293b" 2>/dev/null || true
            if [ ! -f "${'$'}HOME/.config/.loa_xfce_perf_v1" ]; then
                mkdir -p "${'$'}HOME/.config/gtk-3.0" "${'$'}HOME/.config/autostart" 2>/dev/null || true
                _GTK3_INI="${'$'}HOME/.config/gtk-3.0/settings.ini"
                if [ ! -f "${'$'}_GTK3_INI" ]; then
                    printf '[Settings]\ngtk-enable-animations=0\ngtk-cursor-blink=0\ngtk-enable-event-sounds=0\ngtk-enable-input-feedback-sounds=0\n' > "${'$'}_GTK3_INI" 2>/dev/null || true
                elif ! grep -q "gtk-enable-animations" "${'$'}_GTK3_INI" 2>/dev/null; then
                    printf '\ngtk-enable-animations=0\ngtk-cursor-blink=0\ngtk-enable-event-sounds=0\ngtk-enable-input-feedback-sounds=0\n' >> "${'$'}_GTK3_INI" 2>/dev/null || true
                fi
                if command -v xfconf-query >/dev/null 2>&1; then
                    xfconf-query -c xfwm4 -p /general/use_compositing -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xfce4-session -p /startup/ssh-agent/enabled -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xfce4-session -p /startup/gpg-agent/enabled -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c thunar -p /misc-thumbnail-mode -n -t string -s THUMBNAIL_MODE_NEVER 2>/dev/null || true
                    xfconf-query -c xfce4-desktop -p /desktop-icons/show-thumbnails -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xsettings -p /Gtk/EnableAnimations -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xsettings -p /Net/EnableEventSounds -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xsettings -p /Net/EnableInputFeedbackSounds -n -t bool -s false 2>/dev/null || true
                    xfconf-query -c xsettings -p /Net/CursorBlink -n -t bool -s false 2>/dev/null || true
                fi
                for _ad in localsearch-3.desktop tracker-miner-fs-3.desktop at-spi-dbus-bus.desktop geoclue-demo-agent.desktop xfce-polkit.desktop xfce4-power-manager.desktop light-locker.desktop nm-applet.desktop blueman.desktop; do
                    if [ -f "/etc/xdg/autostart/${'$'}_ad" ] && [ ! -f "${'$'}HOME/.config/autostart/${'$'}_ad" ]; then
                        printf '[Desktop Entry]\nHidden=true\n' > "${'$'}HOME/.config/autostart/${'$'}_ad" 2>/dev/null || true
                    fi
                done
                touch "${'$'}HOME/.config/.loa_xfce_perf_v1" 2>/dev/null || true
            fi

            _LOA_LAYOUT_MARKER="${'$'}HOME/.config/.loa_layout_applied"
            _LOA_PREV_LAYOUT=""
            [ -f "${'$'}_LOA_LAYOUT_MARKER" ] && _LOA_PREV_LAYOUT=${'$'}(cat "${'$'}_LOA_LAYOUT_MARKER" 2>/dev/null || true)
            if [ "${'$'}_LOA_PREV_LAYOUT" != "${'$'}_LOA_LAYOUT" ]; then
                mkdir -p "${'$'}HOME/.config" 2>/dev/null || true
                if [ -f "${'$'}HOME/.Xresources" ]; then
                    grep -v '^Xft\.dpi:' "${'$'}HOME/.Xresources" > "${'$'}HOME/.Xresources.tmp" 2>/dev/null || true
                    mv "${'$'}HOME/.Xresources.tmp" "${'$'}HOME/.Xresources" 2>/dev/null || true
                fi
                printf 'Xft.dpi: %s\n' "${'$'}_LOA_DPI" >> "${'$'}HOME/.Xresources" 2>/dev/null || true
                xrdb -merge "${'$'}HOME/.Xresources" 2>/dev/null || true
                if [ "${'$'}_LOA_DE" = "xfce" ] && command -v xfconf-query >/dev/null 2>&1; then
                    xfconf-query -c xsettings -p /Xft/DPI -n -t int -s "${'$'}_LOA_DPI" 2>/dev/null || true
                    xfconf-query -c xsettings -p /Gtk/FontName -n -t string -s "${'$'}_LOA_GTK_FONT" 2>/dev/null || true
                    xfconf-query -c xfce4-panel -p /panels/panel-1/size -n -t int -s "${'$'}_LOA_PANEL_SIZE" 2>/dev/null || true
                    xfconf-query -c xfce4-panel -p /panels/panel-1/icon-size -n -t int -s "${'$'}_LOA_PANEL_ICON" 2>/dev/null || true
                    xfconf-query -c xfce4-panel -p /panels/panel-2/size -n -t int -s "${'$'}_LOA_DOCK_SIZE" 2>/dev/null || true
                    xfconf-query -c xfce4-desktop -p /desktop-icons/icon-size -n -t int -s "${'$'}_LOA_DESK_ICON" 2>/dev/null || true
                    xfconf-query -c xfwm4 -p /general/title_font -n -t string -s "${'$'}_LOA_TITLE_FONT" 2>/dev/null || true
                fi
                printf '%s' "${'$'}_LOA_LAYOUT" > "${'$'}_LOA_LAYOUT_MARKER" 2>/dev/null || true
            fi

            case "${'$'}_LOA_DE" in
                lxqt)
                    export XDG_CURRENT_DESKTOP=LXQt
                    export DESKTOP_SESSION=lxqt
                    export QT_QPA_PLATFORM=xcb
                    if command -v startlxqt >/dev/null 2>&1; then
                        exec startlxqt
                    elif command -v lxqt-session >/dev/null 2>&1; then
                        exec lxqt-session
                    fi
                    ;;
                openbox)
                    export XDG_CURRENT_DESKTOP=Openbox
                    export DESKTOP_SESSION=openbox
                    command -v tint2 >/dev/null 2>&1 && tint2 &
                    if command -v openbox-session >/dev/null 2>&1; then
                        exec openbox-session
                    elif command -v openbox >/dev/null 2>&1; then
                        exec openbox
                    fi
                    ;;
                i3)
                    export XDG_CURRENT_DESKTOP=i3
                    export DESKTOP_SESSION=i3
                    if [ ! -f "${'$'}HOME/.config/i3/config" ]; then
                        mkdir -p "${'$'}HOME/.config/i3" 2>/dev/null || true
                        printf 'set ${'$'}mod Mod1\nfont pango:DejaVu Sans %s\nbindsym ${'$'}mod+Return exec xterm\nbindsym ${'$'}mod+d exec dmenu_run\nbindsym ${'$'}mod+Shift+q kill\nbar {\n  status_command i3status\n}\n' "${'$'}_LOA_FONT_PT" > "${'$'}HOME/.config/i3/config" 2>/dev/null || true
                    fi
                    if command -v i3 >/dev/null 2>&1; then
                        exec i3
                    fi
                    ;;
                *)
                    if command -v startxfce4 >/dev/null 2>&1; then
                        exec startxfce4
                    elif command -v xfce4-session >/dev/null 2>&1; then
                        exec xfce4-session
                    else
                        xfsettingsd --daemon 2>/dev/null || true
                        xfwm4 --compositor=off &
                        xfce4-panel &
                        Thunar --daemon 2>/dev/null &
                        if command -v xfdesktop >/dev/null 2>&1; then
                            exec xfdesktop
                        else
                            exec xterm
                        fi
                    fi
                    ;;
            esac
        """.trimIndent() + "\n"
    }

    fun buildVncServerScript(): String {
        val d = "$"
        return """
            #!/bin/sh
            # LinuxOnAndroid TigerVNC server wrapper for PRoot environments
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:${d}PATH

            ACTION="start"
            DISP=":1"
            GEOM="1280x720"
            DEPTH="24"
            XSTARTUP="/etc/vnc/xstartup"
            SECTYPES="VncAuth"
            LOCALHOST="yes"

            while [ ${d}# -gt 0 ]; do
                case "${d}1" in
                    -list)
                        ACTION="list"
                        shift
                        ;;
                    -kill)
                        ACTION="kill"
                        shift
                        if [ -n "${d}1" ] && [ "${d}1" != "-*" ]; then
                            DISP="${d}1"
                            shift
                        fi
                        ;;
                    -geometry)
                        shift
                        GEOM="${d}1"
                        shift
                        ;;
                    -depth)
                        shift
                        DEPTH="${d}1"
                        shift
                        ;;
                    -xstartup)
                        shift
                        XSTARTUP="${d}1"
                        shift
                        ;;
                    -SecurityTypes)
                        shift
                        SECTYPES="${d}1"
                        shift
                        ;;
                    -localhost)
                        LOCALHOST="yes"
                        shift
                        ;;
                    -nolocalhost)
                        LOCALHOST="no"
                        shift
                        ;;
                    -help|--help|-h)
                        ACTION="help"
                        shift
                        ;;
                    :*)
                        DISP="${d}1"
                        shift
                        ;;
                    *)
                        shift
                        ;;
                esac
            done

            DISP_NUM=${d}(echo "${d}DISP" | tr -d ":")
            [ -z "${d}DISP_NUM" ] && DISP_NUM="1"

            if [ "${d}ACTION" = "help" ]; then
                echo "TigerVNC server wrapper for LinuxOnAndroid (PRoot)"
                echo ""
                echo "Usage:"
                echo "  vncserver [:<display>] [-geometry <width>x<height>] [-depth <depth>] [-SecurityTypes <types>]"
                echo "  vncserver -list"
                echo "  vncserver -kill :<display>"
                echo "  vncserver -help"
                echo ""
                echo "Examples:"
                echo "  vncserver :1"
                echo "  vncserver -geometry 1920x1080"
                echo "  vncserver -list"
                echo "  vncserver -kill :1"
                exit 0
            fi

            if [ "${d}ACTION" = "list" ]; then
                echo "TigerVNC server sessions:"
                echo ""
                printf "%-14s %-11s %s\n" "X DISPLAY #" "RFB PORT" "PROCESS ID"
                FOUND=0

                # 1. Inspect active X11 lock files
                FOUND_DISPS=""
                for lock in /tmp/.X*-lock; do
                    [ -e "${d}lock" ] || continue
                    D_NUM=${d}(basename "${d}lock" | sed 's/\.X//;s/-lock//')
                    PID=${d}(cat "${d}lock" 2>/dev/null | tr -d ' ' | tr -d '\n')
                    if [ -n "${d}PID" ] && ( [ -d "/proc/${d}PID" ] || kill -0 "${d}PID" 2>/dev/null ); then
                        PORT=${d}((5900 + D_NUM))
                        FOUND_DISPS="${d}{FOUND_DISPS}:${d}D_NUM:"
                        printf "%-14s %-11s %s\n" ":${d}D_NUM" "${d}PORT" "${d}PID"
                        FOUND=1
                    fi
                done

                # 2. Inspect running processes for any Xvnc not tracked by locks
                PROCS=${d}( (ps -ef 2>/dev/null || ps aux 2>/dev/null) | grep -v "grep" | grep -v "libproot" | grep -v "printf" | grep "Xvnc" )
                if [ -n "${d}PROCS" ]; then
                    echo "${d}PROCS" | while read -r line; do
                        PID=${d}(echo "${d}line" | awk '{print ${d}2}')
                        D=${d}(echo "${d}line" | grep -E -o ':[0-9]+' | head -n1)
                        D_NUM=${d}(echo "${d}D" | tr -d ':')
                        PORT=""
                        RFB_ARG=${d}(echo "${d}line" | grep -E -o '\-rfbport [0-9]+' | awk '{print ${d}2}')
                        if [ -n "${d}RFB_ARG" ]; then
                            PORT="${d}RFB_ARG"
                        elif [ -n "${d}D_NUM" ]; then
                            PORT=${d}((5900 + D_NUM))
                        fi
                        case "${d}FOUND_DISPS" in
                            *":${d}D_NUM:"*) ;;
                            *)
                                if [ -n "${d}D" ] && [ -n "${d}PORT" ] && [ -n "${d}PID" ]; then
                                    printf "%-14s %-11s %s\n" "${d}D" "${d}PORT" "${d}PID"
                                fi
                                ;;
                        esac
                    done
                fi
                if [ "${d}FOUND" -eq 0 ] && [ -z "${d}PROCS" ]; then
                    echo "No active VNC server sessions found."
                fi
                exit 0
            fi

            if [ "${d}ACTION" = "kill" ]; then
                LOCK="/tmp/.X${d}{DISP_NUM}-lock"
                if [ -e "${d}LOCK" ]; then
                    LPID=${d}(cat "${d}LOCK" 2>/dev/null | tr -d ' ' | tr -d '\n')
                    [ -n "${d}LPID" ] && kill "${d}LPID" 2>/dev/null || true
                fi
                pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || killall -9 Xvnc Xtigervnc 2>/dev/null || true
                rm -f "/tmp/.X${d}{DISP_NUM}-lock" "/tmp/.X11-unix/X${d}{DISP_NUM}" 2>/dev/null || true
                echo "Killed VNC server on display :${d}DISP_NUM"
                exit 0
            fi

            # ACTION = start
            mkdir -p /tmp/.X11-unix /tmp/.ICE-unix "${d}HOME/.vnc" "${d}HOME/.config/tigervnc" /root/.vnc 2>/dev/null
            chmod 1777 /tmp/.X11-unix /tmp/.ICE-unix 2>/dev/null || true
            pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || killall -9 Xvnc Xtigervnc 2>/dev/null || true
            rm -f "/tmp/.X${d}{DISP_NUM}-lock" "/tmp/.X11-unix/X${d}{DISP_NUM}" 2>/dev/null || true

            PW=""
            if [ -f "${d}HOME/.vnc/passwd" ]; then
                PW="-rfbauth ${d}HOME/.vnc/passwd"
            elif [ -f "${d}HOME/.config/tigervnc/passwd" ]; then
                PW="-rfbauth ${d}HOME/.config/tigervnc/passwd"
            elif [ -f "/root/.vnc/passwd" ]; then
                PW="-rfbauth /root/.vnc/passwd"
            fi

            RFB_PORT=${d}((5900 + DISP_NUM))
            LH_ARG=""
            [ "${d}LOCALHOST" = "yes" ] && LH_ARG="-localhost"
            VNC_LOG="${d}HOME/.vnc/vncserver_${d}{DISP_NUM}.log"
            printf "=== VNC session :%s started %s ===\n" "${d}DISP_NUM" "${d}(date 2>/dev/null || echo unknown)" > "${d}VNC_LOG" 2>/dev/null || true
            echo "Starting Xvnc on display :${d}DISP_NUM (${d}GEOM, depth ${d}DEPTH)..."
            Xvnc ":${d}DISP_NUM" -geometry "${d}GEOM" -depth "${d}DEPTH" ${d}PW -SecurityTypes "${d}SECTYPES" -UseBlacklist=0 ${d}LH_ARG >>"${d}VNC_LOG" 2>&1 &
            sleep 1

            if [ -x "${d}XSTARTUP" ]; then
                DISPLAY=":${d}DISP_NUM" "${d}XSTARTUP" >>"${d}VNC_LOG" 2>&1 &
            elif [ -x "${d}HOME/.vnc/xstartup" ]; then
                DISPLAY=":${d}DISP_NUM" "${d}HOME/.vnc/xstartup" >>"${d}VNC_LOG" 2>&1 &
            elif command -v startxfce4 >/dev/null 2>&1; then
                DISPLAY=":${d}DISP_NUM" startxfce4 >>"${d}VNC_LOG" 2>&1 &
            fi

            LAN_IP=""
            if [ -f "/etc/network/proot_interfaces.conf" ]; then
                LAN_IP=${d}(grep "^PRIMARY_IP=" /etc/network/proot_interfaces.conf 2>/dev/null | cut -d= -f2)
            fi
            if [ -z "${d}LAN_IP" ] && [ -f "/etc/hosts" ]; then
                LAN_IP=${d}(grep -v "^#" /etc/hosts 2>/dev/null | grep -v "^127\." | grep -v "^::1" | awk '{print ${d}1}' | head -n1)
            fi

            echo "VNC Server started on port ${d}RFB_PORT (:${d}DISP_NUM)."
            echo "-> Local connection:  127.0.0.1:${d}RFB_PORT"
            if [ "${d}LOCALHOST" != "yes" ] && [ -n "${d}LAN_IP" ] && [ "${d}LAN_IP" != "127.0.0.1" ]; then
                echo "-> Wi-Fi connection:  ${d}LAN_IP:${d}RFB_PORT"
            fi
            echo "-> Log file:          ${d}VNC_LOG"
            echo "-> List sessions:     vncserver -list"
            echo "-> Stop server:       vncserver -kill :${d}DISP_NUM"
        """.trimIndent() + "\n"
    }

    const val COMMON_VNCSERVER_WRAPPER =
        "rm -f /usr/bin/vncserver /usr/local/bin/vncserver /usr/local/sbin/vncserver 2>/dev/null || true; " +
            "printf '#!/bin/sh\\n" +
            "# LinuxOnAndroid TigerVNC server wrapper for PRoot environments\\n" +
            "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\\n" +
            "ACTION=\"start\"; DISP=\":1\"; GEOM=\"1280x720\"; DEPTH=\"24\"; XSTARTUP=\"/etc/vnc/xstartup\"; SECTYPES=\"VncAuth\"; LOCALHOST=\"yes\"\\n" +
            "while [ \$# -gt 0 ]; do\\n" +
            "  case \"\$1\" in\\n" +
            "    -list) ACTION=\"list\"; shift ;;\\n" +
            "    -kill) ACTION=\"kill\"; shift; [ -n \"\$1\" ] && [ \"\$1\" != \"-*\" ] && DISP=\"\$1\" && shift ;;\\n" +
            "    -geometry) shift; GEOM=\"\$1\"; shift ;;\\n" +
            "    -depth) shift; DEPTH=\"\$1\"; shift ;;\\n" +
            "    -xstartup) shift; XSTARTUP=\"\$1\"; shift ;;\\n" +
            "    -SecurityTypes) shift; SECTYPES=\"\$1\"; shift ;;\\n" +
            "    -localhost) LOCALHOST=\"yes\"; shift ;;\\n" +
            "    -nolocalhost) LOCALHOST=\"no\"; shift ;;\\n" +
            "    -help|--help|-h) ACTION=\"help\"; shift ;;\\n" +
            "    :*) DISP=\"\$1\"; shift ;;\\n" +
            "    *) shift ;;\\n" +
            "  esac\\n" +
            "done\\n" +
            "DISP_NUM=\$(echo \"\$DISP\" | tr -d \":\"); [ -z \"\$DISP_NUM\" ] && DISP_NUM=\"1\"\\n" +
            "if [ \"\$ACTION\" = \"help\" ]; then\\n" +
            "  echo \"TigerVNC server wrapper for LinuxOnAndroid (PRoot)\"\\n" +
            "  echo \"\"\\n" +
            "  echo \"Usage:\"\\n" +
            "  echo \"  vncserver [:<display>] [-geometry <width>x<height>] [-depth <depth>] [-SecurityTypes <types>] [-localhost|-nolocalhost]\"\\n" +
            "  echo \"  vncserver -list\"\\n" +
            "  echo \"  vncserver -kill :<display>\"\\n" +
            "  exit 0\\n" +
            "fi\\n" +
            "if [ \"\$ACTION\" = \"list\" ]; then\\n" +
            "  echo \"TigerVNC server sessions:\"\\n" +
            "  echo \"\"\\n" +
            "  printf \"%-14s %-11s %s\\\\n\" \"X DISPLAY #\" \"RFB PORT\" \"PROCESS ID\"\\n" +
            "  FOUND=0\\n" +
            "  FOUND_DISPS=\"\"\\n" +
            "  for lock in /tmp/.X*-lock; do\\n" +
            "    [ -e \"\$lock\" ] || continue\\n" +
            "    D_NUM=\$(basename \"\$lock\" | sed \"s/\\.X//;s/-lock//\")\\n" +
            "    PID=\$(cat \"\$lock\" 2>/dev/null | tr -d \" \" | tr -d \"\\n\")\\n" +
            "    if [ -n \"\$PID\" ] && ( [ -d \"/proc/\$PID\" ] || kill -0 \"\$PID\" 2>/dev/null ); then\\n" +
            "      PORT=\$((5900 + D_NUM))\\n" +
            "      FOUND_DISPS=\"\${FOUND_DISPS}:\$D_NUM:\"\\n" +
            "      printf \"%-14s %-11s %s\\\\n\" \":\$D_NUM\" \"\$PORT\" \"\$PID\"\\n" +
            "      FOUND=1\\n" +
            "    fi\\n" +
            "  done\\n" +
            "  PROCS=\$( (ps -ef 2>/dev/null || ps aux 2>/dev/null) | grep -v grep | grep -v libproot | grep -v printf | grep Xvnc )\\n" +
            "  if [ -n \"\$PROCS\" ]; then\\n" +
            "    echo \"\$PROCS\" | while read -r line; do\\n" +
            "      PID=\$(echo \"\$line\" | awk \"{print \\\$2}\")\\n" +
            "      D=\$(echo \"\$line\" | grep -E -o \":[0-9]+\" | head -n1)\\n" +
            "      D_NUM=\$(echo \"\$D\" | tr -d \":\")\\n" +
            "      PORT=\"\"\\n" +
            "      RFB_ARG=\$(echo \"\$line\" | grep -E -o \"\\\\-rfbport [0-9]+\" | awk \"{print \\\$2}\")\\n" +
            "      [ -n \"\$RFB_ARG\" ] && PORT=\"\$RFB_ARG\" || PORT=\$((5900 + D_NUM))\\n" +
            "      case \"\$FOUND_DISPS\" in\\n" +
            "        *\":\$D_NUM:\"*) ;;\\n" +
            "        *) [ -n \"\$D\" ] && [ -n \"\$PORT\" ] && [ -n \"\$PID\" ] && printf \"%-14s %-11s %s\\\\n\" \"\$D\" \"\$PORT\" \"\$PID\" ;;\\n" +
            "      esac\\n" +
            "    done\\n" +
            "  fi\\n" +
            "  if [ \"\$FOUND\" -eq 0 ] && [ -z \"\$PROCS\" ]; then\\n" +
            "    echo \"No active VNC server sessions found.\"\\n" +
            "  fi\\n" +
            "  exit 0\\n" +
            "fi\\n" +
            "if [ \"\$ACTION\" = \"kill\" ]; then\\n" +
            "  LOCK=\"/tmp/.X\${DISP_NUM}-lock\"\\n" +
            "  if [ -e \"\$LOCK\" ]; then\\n" +
            "    LPID=\$(cat \"\$LOCK\" 2>/dev/null | tr -d \" \" | tr -d \"\\n\")\\n" +
            "    [ -n \"\$LPID\" ] && kill \"\$LPID\" 2>/dev/null || true\\n" +
            "  fi\\n" +
            "  pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || killall -9 Xvnc Xtigervnc 2>/dev/null || true\\n" +
            "  rm -f \"/tmp/.X\${DISP_NUM}-lock\" \"/tmp/.X11-unix/X\${DISP_NUM}\" 2>/dev/null || true\\n" +
            "  echo \"Killed VNC server on display :\$DISP_NUM\"; exit 0\\n" +
            "fi\\n" +
            "mkdir -p /tmp/.X11-unix /tmp/.ICE-unix \"\$HOME/.vnc\" \"\$HOME/.config/tigervnc\" /root/.vnc 2>/dev/null; chmod 1777 /tmp/.X11-unix /tmp/.ICE-unix 2>/dev/null || true\\n" +
            "pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || killall -9 Xvnc Xtigervnc 2>/dev/null || true; rm -f \"/tmp/.X\${DISP_NUM}-lock\" \"/tmp/.X11-unix/X\${DISP_NUM}\" 2>/dev/null || true\\n" +
            "PW=\"\"; if [ -f \"\$HOME/.vnc/passwd\" ]; then PW=\"-rfbauth \$HOME/.vnc/passwd\"; elif [ -f \"\$HOME/.config/tigervnc/passwd\" ]; then PW=\"-rfbauth \$HOME/.config/tigervnc/passwd\"; elif [ -f \"/root/.vnc/passwd\" ]; then PW=\"-rfbauth /root/.vnc/passwd\"; fi\\n" +
            "RFB_PORT=\$((5900 + DISP_NUM))\\n" +
            "LH_ARG=\"\"; [ \"\$LOCALHOST\" = \"yes\" ] && LH_ARG=\"-localhost\"\\n" +
            "VNC_LOG=\"\$HOME/.vnc/vncserver_\${DISP_NUM}.log\"\\n" +
            "printf \"=== VNC session :%s started %s ===\\\\n\" \"\$DISP_NUM\" \"\$(date 2>/dev/null || echo unknown)\" > \"\$VNC_LOG\" 2>/dev/null || true\\n" +
            "echo \"Starting Xvnc on display :\$DISP_NUM (\$GEOM, depth \$DEPTH)...\"\\n" +
            "XVNC_BIN=\"Xvnc\"; command -v Xvnc >/dev/null 2>&1 || XVNC_BIN=\"Xtigervnc\"\\n" +
            "\$XVNC_BIN \":\$DISP_NUM\" -geometry \"\$GEOM\" -depth \"\$DEPTH\" \$PW -SecurityTypes \"\$SECTYPES\" -UseBlacklist=0 \$LH_ARG >>\"\$VNC_LOG\" 2>&1 &\\n" +
            "sleep 1\\n" +
            "if [ -x \"\$XSTARTUP\" ]; then DISPLAY=\":\$DISP_NUM\" \"\$XSTARTUP\" >>\"\$VNC_LOG\" 2>&1 & elif [ -x \"\$HOME/.vnc/xstartup\" ]; then DISPLAY=\":\$DISP_NUM\" \"\$HOME/.vnc/xstartup\" >>\"\$VNC_LOG\" 2>&1 & elif command -v startxfce4 >/dev/null 2>&1; then DISPLAY=\":\$DISP_NUM\" startxfce4 >>\"\$VNC_LOG\" 2>&1 & fi\\n" +
            "LAN_IP=\"\"; [ -f /etc/network/proot_interfaces.conf ] && LAN_IP=\$(grep \"^PRIMARY_IP=\" /etc/network/proot_interfaces.conf 2>/dev/null | cut -d= -f2); [ -z \"\$LAN_IP\" ] && [ -f /etc/hosts ] && LAN_IP=\$(grep -v \"^#\" /etc/hosts 2>/dev/null | grep -v \"^127\\\\.\" | grep -v \"^::1\" | awk \"{print \\\$1}\" | head -n1)\\n" +
            "echo \"VNC Server started on port \$RFB_PORT (:\$DISP_NUM).\"\\n" +
            "echo \"-> Local connection:  127.0.0.1:\$RFB_PORT\"\\n" +
            "[ \"\$LOCALHOST\" != \"yes\" ] && [ -n \"\$LAN_IP\" ] && [ \"\$LAN_IP\" != \"127.0.0.1\" ] && echo \"-> Wi-Fi connection:  \$LAN_IP:\$RFB_PORT\"\\n" +
            "echo \"-> Log file:          \$VNC_LOG\"\\n" +
            "echo \"-> List sessions:     vncserver -list\"\\n" +
            "echo \"-> Stop server:       vncserver -kill :\$DISP_NUM\"\\n' > /usr/bin/vncserver && chmod 755 /usr/bin/vncserver && cp /usr/bin/vncserver /usr/local/bin/vncserver 2>/dev/null || true; chmod 755 /usr/local/bin/vncserver 2>/dev/null || true"

    /**
     * Checks whether [file] begins with the 4-byte ELF magic header (\x7FELF).
     * Uses [java.io.InputStream.read] for Android API 23+ compatibility (avoids Java 11 InputStream.readNBytes).
     */
    fun isElfBinary(file: File): Boolean {
        return try {
            file.inputStream().use { stream ->
                val header = ByteArray(4)
                var totalRead = 0
                while (totalRead < 4) {
                    val n = stream.read(header, totalRead, 4 - totalRead)
                    if (n == -1) break
                    totalRead += n
                }
                totalRead == 4 &&
                    header[0] == 0x7F.toByte() &&
                    header[1] == 'E'.code.toByte() &&
                    header[2] == 'L'.code.toByte() &&
                    header[3] == 'F'.code.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private val ORPHAN_DESKTOP_COMM_NAMES: Set<String> = setOf(
        "Xvnc",
        "Xtigervnc",
        "xfce4-session",
        "xfwm4",
        "xfce4-panel",
        "xfdesktop",
        "xfsettingsd",
        "xfconfd",
        "Thunar",
        "wrapper-2.0",
        "dbus-daemon",
        "ssh-agent",
        "gpg-agent",
        "gvfsd",
        "gvfsd-metadata",
        "gvfsd-trash",
        "gvfs-udisks2-vo",
        "dconf-service",
        "localsearch-3",
        "tumblerd",
        "xdg-desktop-por",
        "xdg-permission-",
        "at-spi-bus-laun",
        "glycin-image-rs",
        "glycin-svg",
        "glycin-heif",
        "glycin-jxl",
        "lxqt-session",
        "lxqt-panel",
        "pcmanfm-qt",
        "openbox",
        "tint2",
        "i3",
        "i3bar",
        "i3status"
    )

    /**
     * Terminates lingering XFCE / VNC / D-Bus child processes belonging to this app UID so
     * orphaned daemons from previous sessions cannot exhaust Android's Phantom Process Killer limit.
     */
    fun killOrphanedDesktopProcesses(): Int {
        val myPid = android.os.Process.myPid()
        var killedCount = 0
        val procEntries = try {
            File("/proc").listFiles()
        } catch (_: Exception) {
            null
        } ?: return 0

        for (entry in procEntries) {
            val pid = entry.name.toIntOrNull() ?: continue
            if (pid == myPid) continue
            try {
                val comm = File(entry, "comm").readText().trim()
                if (comm in ORPHAN_DESKTOP_COMM_NAMES) {
                    android.os.Process.sendSignal(pid, 9)
                    killedCount++
                }
            } catch (_: Exception) {
                // Process already exited or belongs to another UID
            }
        }
        return killedCount
    }

    /**
     * Appends [line] to [currentLogs] while capping total length at [maxChars] (trimming from the start
     * at a newline boundary) so long package installations cannot cause O(N^2) UI text layout ANRs.
     */
    fun appendBoundedLog(currentLogs: String, line: String, maxChars: Int = 32_000): String {
        val combined = "$currentLogs$line\n"
        if (combined.length <= maxChars) return combined
        val overflow = combined.length - maxChars
        val cutAt = combined.indexOf('\n', overflow)
        return if (cutAt != -1 && cutAt + 1 < combined.length) {
            combined.substring(cutAt + 1)
        } else {
            combined.takeLast(maxChars)
        }
    }

    /**
     * Builds the guest shell command to launch XFCE against the embedded `:0` Native X11 server
     * (`libXlorie.so`) listening on `/tmp/.X11-unix/X<displayNum>`.
     * Does NOT delete `/tmp/.X11-unix/X*` because that socket is owned by the host `:x11` service.
     */
    fun buildNativeX11SessionCommand(
        displayNum: Int = 0,
        userHome: String = "/root",
        targetUser: String = "root",
        audioEnabled: Boolean = true,
        audioPort: Int = DEFAULT_PULSE_AUDIO_PORT,
        desktopEnv: DesktopEnvironment = DesktopEnvironment.XFCE,
        layoutPreset: DesktopLayoutPreset = DesktopLayoutPreset.DESKTOP_CLASSIC
    ): String {
        val d = "$"
        return buildString {
            append("export DISPLAY=:$displayNum; ")
            append("export LOA_DESKTOP_ENV=${desktopEnv.envValue}; export LOA_LAYOUT_PRESET=${layoutPreset.envValue}; ")
            append("_LOA_RT=\"/tmp/runtime-$targetUser\"; mkdir -p \"${d}_LOA_RT\" 2>/dev/null || true; chmod 700 \"${d}_LOA_RT\" 2>/dev/null || true; export XDG_RUNTIME_DIR=\"${d}_LOA_RT\"; ")
            if (audioEnabled) {
                append("export PULSE_SERVER=tcp:127.0.0.1:$audioPort; export PULSE_LATENCY_MSEC=60; ")
            }
            append("export HOME=$userHome; ")
            append("export USER=$targetUser; ")
            append("export LOGNAME=$targetUser; ")
            append("mkdir -p $userHome/.vnc 2>/dev/null || true; ")
            append("X11_LOG=\"$userHome/.vnc/x11_display_${displayNum}.log\"; ")
            append(": > \"${d}X11_LOG\" 2>/dev/null || true; ")
            append("if [ -x $userHome/.vnc/xstartup ]; then ")
            append("sh $userHome/.vnc/xstartup >> \"${d}X11_LOG\" 2>&1; ")
            append("elif [ -x /etc/vnc/xstartup ]; then ")
            append("sh /etc/vnc/xstartup >> \"${d}X11_LOG\" 2>&1; ")
            append("else ")
            append("exec startxfce4 >> \"${d}X11_LOG\" 2>&1; ")
            append("fi")
        }
    }

    /**
     * Locates the XKB keyboard configuration directory inside a container rootfs on the host filesystem.
     * Checks `usr/share/xkeyboard-config-2` first so absolute guest symlinks at `usr/share/X11/xkb`
     * pointing to `/usr/share/xkeyboard-config-2` do not fail host-side access checks.
     */
    fun resolveXkbConfigRoot(rootfsDir: File): File? {
        val candidates = listOf(
            File(rootfsDir, "usr/share/xkeyboard-config-2"),
            File(rootfsDir, "usr/share/X11/xkb"),
            File(rootfsDir, "etc/X11/xkb")
        )
        return candidates.firstOrNull { dir ->
            dir.isDirectory && (dir.list()?.isNotEmpty() == true)
        }
    }

    enum class DesktopStartupStage {
        STARTING_SESSION,
        WINDOW_MANAGER_READY,
        PANEL_READY,
        DESKTOP_READY
    }

    private val ALT_DESKTOP_COMM_NAMES = setOf(
        "lxqt-session",
        "mate-session",
        "openbox",
        "i3"
    )

    /**
     * Inspects `/proc/<pid>/comm` to report how far XFCE (or another desktop/WM) has booted.
     */
    fun detectDesktopStartupStage(): DesktopStartupStage {
        val myPid = android.os.Process.myPid()
        val procEntries = try {
            File("/proc").listFiles()
        } catch (_: Exception) {
            null
        } ?: return DesktopStartupStage.STARTING_SESSION

        val activeComms = HashSet<String>()
        for (entry in procEntries) {
            val pid = entry.name.toIntOrNull() ?: continue
            if (pid == myPid) continue
            try {
                activeComms.add(File(entry, "comm").readText().trim())
            } catch (_: Exception) {
                // Process exited or belongs to another UID
            }
        }

        if ("xfdesktop" in activeComms || activeComms.any { it in ALT_DESKTOP_COMM_NAMES }) {
            return DesktopStartupStage.DESKTOP_READY
        }
        if ("xfce4-panel" in activeComms) {
            return DesktopStartupStage.PANEL_READY
        }
        if ("xfwm4" in activeComms || "xfce4-session" in activeComms) {
            return DesktopStartupStage.WINDOW_MANAGER_READY
        }
        return DesktopStartupStage.STARTING_SESSION
    }

    /**
     * Checks `/proc/<pid>/comm` for any active desktop window manager or panel process belonging to this UID.
     */
    fun isDesktopEnvironmentProcessRunning(): Boolean {
        return detectDesktopStartupStage() == DesktopStartupStage.DESKTOP_READY
    }
}
