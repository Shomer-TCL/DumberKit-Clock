#!/usr/bin/env bash
# Two alarms (one on for Monday to Friday 7:00, one off), two timers, some time zones; the questions of the first start answered
pkg=$1 here=$(dirname "$0") dir=/data/data/$1
adb shell "settings put global auto_time 0; setprop persist.sys.timezone America/New_York; appops set $pkg SYSTEM_ALERT_WINDOW allow; svc power stayon true"
adb shell "$(cat "$here/main.txt")"; sleep 8; adb shell am force-stop "$pkg"
adb shell "date 122711002026.00"
sql() { adb shell "sqlite3 $dir/databases/$1 \"$2\""; }
sql alarms.db "UPDATE contacts SET is_enabled=1,label='Shacharis' WHERE id=1; UPDATE contacts SET label='Walk' WHERE id=2; SELECT * FROM contacts;"
sql app.db "INSERT INTO timers (seconds,state,vibrate,soundUri,soundTitle,label,createdAt,oneShot) SELECT 5,state,vibrate,soundUri,soundTitle,'Tea',createdAt+1,0 FROM timers LIMIT 1; UPDATE timers SET label='Challah' WHERE label=''; SELECT id,seconds,label,state FROM timers;"
adb shell "sed -i 's#</map>#<set name=\"selected_time_zones\"><string>9</string><string>27</string><string>45</string></set></map>#' $dir/shared_prefs/Prefs.xml"
adb shell "chown -R \$(stat -c %u:%g $dir) $dir/databases $dir/shared_prefs; restorecon -R $dir; cat $dir/shared_prefs/Prefs.xml"
adb logcat -c
