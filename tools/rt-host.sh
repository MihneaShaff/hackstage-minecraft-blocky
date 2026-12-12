# runs on the host: container for one worktree, made once. $1 name, $2 worktree path on the Mac
set -eu
B=/opt/nebuniru-test; N=$1; W=$2; R=$B/rigs/$N; mkdir -p $B/slots
case "$N" in ""|*/*|.*) echo "bad name"; exit 1;; esac
if [ ! -d "$R" ]; then
  mkdir -p "$R.new"; cp -a $B/base/srv "$R.new/"; cp -al $B/base/mc $B/base/mc3 "$R.new/"
  for m in mc mc3; do mkdir -p "$R.new/$m/game"; cp $B/base/$m/options.txt $B/base/$m/servers.dat "$R.new/$m/game/"; done
  cp -a $B/base/live $B/base/go.py $B/base/srv.sh $B/base/rig.sh "$R.new/"; cp -a $B/gradle "$R.new/gradle"; mv "$R.new" "$R"
fi
cp $B/base/rig.sh "$R/rig.sh"
[ -d "$B/src/$N" ] || { [ -d $B/src-seed ] && cp -a $B/src-seed "$B/src/$N" || mkdir -p "$B/src/$N"; }
docker start "neb-$N" >/dev/null 2>&1 || docker run -d --name "neb-$N" --init --cgroup-parent nebuniru.slice --cpus 5 --memory 7g --memory-swap 7g --pids-limit 3000 \
  --security-opt no-new-privileges --cap-drop NET_RAW --log-opt max-size=5m --shm-size 512m \
  -e GRADLE_USER_HOME=/rig/gradle -v "$B/src/$N:$W" -v "$R:/rig" -v "$B/slots:/slots" -e RIG_NAME="$N" \
  -v $B/base/attachments:/root/.t3/userdata/attachments/nibiru-ui:ro nebuniru-test sleep infinity >/dev/null
