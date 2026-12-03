"""Build against an installed NeoForge 21.1.268 dedicated server with a Java 21 JDK."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("server", type=Path, help="NeoForge installation containing libraries/")
parser.add_argument("tectonics", type=Path, help="Realistic Tectonics 0.1.4 NeoForge JAR")
args = parser.parse_args()
base = Path(__file__).resolve().parent
libs = sorted((args.server / "libraries").rglob("*.jar"),
              key=lambda p: ("universal" not in p.name and "server" not in p.name, "srg" not in p.name))
if not libs or not args.tectonics.is_file():
    parser.error("Check the server folder and tectonics JAR paths.")
classpath = os.pathsep.join(p.resolve().as_posix() for p in [args.tectonics, *libs])
with tempfile.TemporaryDirectory() as work:
    classes = Path(work) / "classes"
    classes.mkdir()
    argfile = Path(work) / "compile.args"
    argfile.write_text(f'--release 21 -proc:none -cp "{classpath}" -d "{classes.as_posix()}"\n'
                       f'"{(base / "src/asterra/Atlas.java").as_posix()}"\n',encoding="utf-8")
    subprocess.run(["javac", "@" + str(argfile)], check=True)
    output = base / "asterra-0.2.0.jar"
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as jar:
        for root in (base / "res", classes):
            for file in root.rglob("*"):
                if file.is_file():
                    jar.write(file, file.relative_to(root))
    print(output)
