#!/bin/bash
set -eu
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
src=app/src/main/java/com/example
pids=()
for name in org/jetbrains/kotlin/kotlin-{compiler,stdlib,script-runtime,reflect}/2.1.20 org/jetbrains/intellij/deps/trove4j/1.0.20200330 org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0 org/jetbrains/annotations/13.0;do
  ver=${name##*/}; item=${name%/*};item=${item##*/}
  (
    for base in https://maven-central.storage-download.googleapis.com/maven2 https://repo.maven.apache.org/maven2 https://repo1.maven.org/maven2; do
      if curl -fsSL --connect-timeout 12 --max-time 120 --retry 1 "$base/$name/$item-$ver.jar" -o "$d/$item.jar" && jar tf "$d/$item.jar" >/dev/null; then
        exit 0
      fi
    done
    echo "Could not download $item-$ver.jar" >&2
    exit 1
  ) &
  pids+=("$!")
done
for pid in "${pids[@]}"; do wait "$pid"; done
sed -e '/import android.opengl/d' -e '/^class GpuMesh/,/^class MeshBuilder/ c\class GpuMesh(val data:FloatArray){fun dispose(){}}\nclass MeshBuilder {' "$src/engine/Mesh.kt" > "$d/Mesh.kt"
java -cp "$d/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$d/kotlin-stdlib.jar" -d "$d/classes" "$d/Mesh.kt" "$src"/data/{GameModels,CarCatalog}.kt "$src/engine/CarMeshBuilder.kt" "$src"/engine/{CityBuilder,Walkers,Ahar,Iran,VehiclePhysics,TrafficSystem,Districts,Streets,Routes}.kt tools/CityCheck.kt tools/Export.kt
java -cp "$d/classes:$d/*" ExportKt "$d"
python3 tools/pack.py "$d"
python3 tools/miniatures.py
