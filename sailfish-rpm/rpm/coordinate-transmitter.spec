Name:       coordinate-transmitter
Summary:    Coordinate Transmitter watcher for Sailfish OS
Version:    0.1.0
Release:    2
License:    MIT
Group:      Applications/System
BuildArch:  noarch

Source0:    gmpm_watch.py
Source1:    coordinate-transmitter-watcher.service

%description
Watches for coordinate files written by the Android helper app and opens them in Pure Maps.

%prep

%build

%install
mkdir -p %{buildroot}/usr/share/coordinate-transmitter
mkdir -p %{buildroot}/usr/lib/systemd/user

install -m 0755 %{SOURCE0} %{buildroot}/usr/share/coordinate-transmitter/gmpm_watch.py
install -m 0644 %{SOURCE1} %{buildroot}/usr/lib/systemd/user/coordinate-transmitter-watcher.service

%post
mkdir -p /home/defaultuser/android_storage/Download/GMapsToPureMaps || true
su - defaultuser -c 'systemctl --user daemon-reload' >/dev/null 2>&1 || true
su - defaultuser -c 'systemctl --user enable coordinate-transmitter-watcher.service' >/dev/null 2>&1 || true
su - defaultuser -c 'systemctl --user restart coordinate-transmitter-watcher.service' >/dev/null 2>&1 || true

%preun
if [ "$1" = 0 ]; then
    su - defaultuser -c 'systemctl --user stop coordinate-transmitter-watcher.service' >/dev/null 2>&1 || true
    su - defaultuser -c 'systemctl --user disable coordinate-transmitter-watcher.service' >/dev/null 2>&1 || true
fi

%files
/usr/share/coordinate-transmitter/gmpm_watch.py
/usr/lib/systemd/user/coordinate-transmitter-watcher.service

%changelog
* Tue Apr 15 2026 Polat Birdal <polatbirdal678@gmail.com> - 0.1.0-2
- Switch watcher from system service to user service
