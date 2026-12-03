"""Build the Asterra add-on with your installed NeoForge server and client and Java 21 JDK."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("server", type=Path, help="NeoForge 21.1.268 dedicated server")
parser.add_argument("tectonics", type=Path, help="Realistic Tectonics 0.1.4 jar")
parser.add_argument("portals", type=Path, help="Immersive Portals 6.0.7 jar")
parser.add_argument("--client", required=True, type=Path, help="Minecraft launcher folder containing the installed NeoForge client libraries")
parser.add_argument("--survey", type=Path, help="run the seed-42 geometry fixture against a saved planet.bin")
args = parser.parse_args()
base = Path(__file__).resolve().parent
libs = sorted((args.server / "libraries").rglob("*.jar"),
              key=lambda p: ("universal" not in p.name and "server" not in p.name, "srg" not in p.name))
neo = next(p for p in libs if p.name=="neoforge-21.1.268-universal.jar")
client_libs=list((args.client/"libraries").rglob("*.jar"))
client=next((p for p in client_libs if p.name.startswith("client-1.21.1-") and p.name.endswith("-srg.jar")),None)
patched=next((p for p in client_libs if p.name=="neoforge-21.1.268-client.jar"),None)
if not client or not patched:parser.error("--client must contain installed NeoForge 21.1.268 Minecraft 1.21.1 client libraries")
with tempfile.TemporaryDirectory() as temp:
    work = Path(temp)
    with zipfile.ZipFile(neo) as upstream:
        extras = work / "mixinextras.jar"
        extras.write_bytes(upstream.read("META-INF/jarjar/mixinextras-neoforge-0.5.5.jar"))
    classes=work / "classes"
    classes.mkdir()
    cp=os.pathsep.join(p.resolve().as_posix() for p in [args.tectonics,args.portals,extras,patched,client,*libs,*client_libs])
    options=work / "compile.args"
    options.write_text(f'--release 21 -proc:none -classpath "{cp}" -d "{classes.as_posix()}"\n'
                       + "\n".join(f'"{p.as_posix()}"' for p in (base / "src").rglob("*.java")),encoding="utf-8")
    subprocess.run(["javac","@"+str(options)],check=True)
    with zipfile.ZipFile(base/"asterra-0.3.1.jar","w",zipfile.ZIP_DEFLATED) as output:
        for root in [base/"res",classes]:
            for p in root.rglob("*"):
                if p.is_file():output.write(p,p.relative_to(root))
    print(base/"asterra-0.3.1.jar")
    if args.survey:
        testcp=classes.resolve().as_posix()+os.pathsep+cp
        options.write_text(f'--release 21 -proc:none -classpath "{testcp}" -d "{classes.as_posix()}"\n'
                           f'"{(base/"tests/SurveyFixtures.java").as_posix()}"', encoding="utf-8")
        subprocess.run(["javac","@"+str(options)],check=True)
        run=work/"survey.args"
        run.write_text(f'-XX:ActiveProcessorCount=4 -Xmx2G -cp "{testcp}" asterra.SurveyFixtures "{args.survey.resolve().as_posix()}"',encoding="utf-8")
        subprocess.run(["java","@"+str(run)],check=True)
