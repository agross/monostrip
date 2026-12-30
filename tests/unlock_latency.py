"""Measure unlock to first MonoStrip draw for the current process, using ADB."""
import datetime
import re
import subprocess

def adb(*args):
    return subprocess.check_output(['adb', 'shell', *args], text=True)

def samples(lines, pid):
    unlocked = None
    waking = False
    for line in lines:
        if not re.match(r'^\d\d-\d\d ', line):
            continue
        moment = datetime.datetime.strptime('2000-'+line[:18], '%Y-%m-%d %H:%M:%S.%f')
        if 'am_proc_start' in line:
            waking = False
            unlocked = None
        elif 'screen_toggled' in line:
            waking = line.rstrip().endswith(': 1')
            unlocked = None
        elif waking and 'wm_set_keyguard_shown' in line and '[0,0,0,' in line:
            unlocked = moment
            waking = False
        elif unlocked and re.search(r'viewroot_draw_event\(\s*'+re.escape(pid)+r'\): .*VRI\[MonoStrip\].*reportDrawFinished',line):
            yield unlocked, round((moment-unlocked).total_seconds()*1000)
            unlocked = None

if __name__ == '__main__':
    pid = adb('pidof', 'de.therightstuff.monostrip').strip()
    events = adb('logcat -b events -d -t 6000 -v time | grep -E "am_proc_start.*de.therightstuff.monostrip,|screen_toggled|wm_set_keyguard_shown|viewroot_draw_event.*VRI\\[MonoStrip\\]"')
    rows = list(samples(events.splitlines(), pid))
    if not rows:
        print("No complete unlock and draw pair for this process yet.")
    for timestamp, delay in rows:
        print(timestamp.time(), delay, "ms")
