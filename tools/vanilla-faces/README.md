# Updating the block masks

The site generator has no server dependency. To regenerate its state table, extract
`META-INF/versions` and `META-INF/libraries` from Mojang’s vanilla 26.4 server
(SHA1 61082a6d523bb729ae1e775a0c3c74bdee576c27) in a temporary directory.
Copy Probe.java and group.py there. Using Java 25 in the build container run

```sh
CP="$(find META-INF -name '*.jar' | paste -sd: -)"
java -cp "$CP" Probe.java
python3 group.py > vanilla-faces.txt
```

Copy the text file into the core plugin resources. No server starts. Probe queries
sturdy faces, centre support and the wall coverage tests at the origin in an empty
world. The table stores blocks with identical results together. Each line contains
names, ordered properties (default first), then the masks in Cartesian product order.
A single mask covers all permutations. Check connection exceptions and wall post
override tags on a version change.
