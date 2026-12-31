#!/bin/bash
# Starts a real Forge server with the built jar, builds the base and lets the staff and anomalies run.
set -e
root=$(pwd); mkdir -p /tmp/server/mods && cd /tmp/server
curl -sSfLo installer.jar https://maven.minecraftforge.net/net/minecraftforge/forge/1.16.5-36.2.39/forge-1.16.5-36.2.39-installer.jar
java -jar installer.jar --installServer > installer.out
cp "$root"/build/libs/*.jar mods/
echo eula=true > eula.txt
printf 'level-type=flat\nonline-mode=false\nspawn-protection=0\nmax-tick-time=-1\n' > server.properties
mkfifo input
java -Xmx3G -jar forge-1.16.5-36.2.39.jar nogui < input > server.log 2>&1 &
server=$!
exec 3> input
wait_for() { for i in $(seq 1 $2); do grep -q "$1" server.log && return 0; kill -0 $server 2>/dev/null || break; sleep 1; done; echo "no '$1' in log"; tail -60 server.log; exit 1; }
say() { kill -0 $server 2>/dev/null || { echo "server died"; grep -n -A30 -m3 "Exception\|Error" server.log; exit 1; }; echo "$1" >&3; sleep ${2:-1}; }
wait_for 'Done (' 300
say "forceload add -170 -220 -1 40"
say "forceload add 0 -220 170 40" 5
say "forceload add 230 -120 370 5" 5
say "execute positioned 0 4 10 run facility build"
wait_for 'Facility built' 600
sleep 30
say "execute if entity @e[type=scpfacility:npc_guard]"
sleep 120
say "execute positioned 0 9 -60 run facility status" 30
say "execute positioned 0 9 -60 run facility status" 3
say "execute positioned 0 9 -60 run facility mission patrol" 100
say "execute positioned 0 9 -60 run facility mission recon" 250
# the facility system: pages and actions, and one experiment
for p in dashboard map map:2 map:-1 database database:scp_173 labs security doors reactor medical mtf armory missions stats log o5; do say "facility system $p"; done
say "execute positioned 0 9 -60 run facility run test scp_999 observe" 120
say "execute positioned 0 9 -60 run facility system log" 3
for a in quartz_crab lantern_wisp magnet_knot ink_slug spring_hopper moss_giant frost_shade; do say "summon scpfacility:$a -40 9 -95"; done
sleep 60
say "facility alarm on" 30
say "facility lockdown on" 90
say "execute positioned 0 9 -60 run facility status" 3
say "facility lockdown off"
say "facility doors open" 10
say "facility doors close" 10
say "summon tnt 0 11 -40" 20
say "execute positioned 0 9 -60 run facility status" 3
for v in car bus helicopter transport_plane fighter_jet excavator forklift; do say "summon scpfacility:vehicle_$v 0 13 30"; done
sleep 10
say "summon scpfacility:rocket 0 30 30 {Motion:[0.0,-1.0,0.0]}" 5
say "execute positioned 300 4 10 run facility city"
wait_for 'City built' 400
say "save-all" 10
say "stop"
wait $server || true
echo '--- results ---'
# Forge's own config watcher sometimes reads a half-written file: not ours
grep -vE 'nightconfig|FileWatcher' server.log > clean.log
grep -E 'City built|rocket |system |experiment |mission [a-z]+ |refused|staff |intruders=|Facility built|Test passed|Test failed|Unknown|Incorrect' server.log || true
if grep -nE 'Exception|Caught error|crash-report|Encountered an unexpected|/ERROR\].*scpfacility|Could not|Unable to summon' clean.log; then
  echo 'server log has problems'; grep -n -A25 -m3 'Exception' clean.log; exit 1
fi
grep -q 'Test passed' server.log
# teams leave on missions and come back
grep -qE 'mission patrol (done|failed)' server.log
grep -qE 'mission recon (done|failed)' server.log
# the terminal answers and the experiment runs to its end
grep -qE 'system page map rows=[0-9]+ rooms=[1-9]' server.log
grep -qE 'system page dashboard rows=[1-9]' server.log
grep -qE 'system run test scp_999 observe: ok' server.log
grep -qE 'experiment [a-z0-9_]+ observe done' server.log
grep -q 'rocket exploded' server.log
# only Class-D may be inside the cells, and the guards must have brought some there
grep 'intruders=' server.log | tail -n 1 | grep -q 'intruders=0 '
grep -qE 'prisoners_in_cells=[1-9]' server.log
# the staff are at work and the anomalies are still in their chambers
grep -qE 'working=([5-9]|[1-9][0-9])' server.log
# some are asleep or sitting at a table
grep -qE 'resting=([3-9]|[1-9][0-9])' server.log
# in a lockdown the staff get out of the building
grep -qE 'evacuated=([5-9]|[1-9][0-9])' server.log
grep 'intruders=' server.log | tail -n 1 | grep -q 'contained=16'
