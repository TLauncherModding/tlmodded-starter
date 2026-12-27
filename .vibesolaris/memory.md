# TLModded Starter

- GitHub Releases build and publish on Linux when a `vX.Y.Z` tag matching `pom.xml` is pushed. A mismatched tag fails the release build before artifact upload.
- The startup splash bundles `src/main/resources/com/asbestosstar/tlmoddedstarter/tlmoddinglogo.png`. When BootstrapMain starts a separate JVM, the existing startup marker carries the resolved TLauncher version until startup finishes and the marker is removed.
