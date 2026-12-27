"""Makes everything of the story from the texts and scripts in this folder. usage: python scripts/story/build.py"""
import pathlib,subprocess,sys
HERE=pathlib.Path(__file__).resolve().parent;R=HERE.parents[1]/'src/main/resources';A=R/'assets/tensura_anotherworld'
for a in(['story.py',R/'data/tensura_anotherworld/story'],['data.py',R],['sculpt.py',A],['recolour.py',A]):
    subprocess.check_call([sys.executable,str(HERE/a[0]),str(a[1]).replace('\\','/')])
