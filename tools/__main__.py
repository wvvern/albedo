import sys

from mod_tools.cli import main

from tools.config import CONFIG

raise SystemExit(main(sys.argv[1:], CONFIG))
