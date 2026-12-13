#!/bin/bash
python3 -c "import playwright" 2>/dev/null || (pip3 install playwright && python3 -m playwright install chromium)
python3 app.py