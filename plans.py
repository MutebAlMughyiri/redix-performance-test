# Copyright 2026 Tech Details. All rights reserved.
# Use of this file is governed by the LICENSE file at the root of this repository.

"""Lists each of redix-api's queries whose plan, on a run's database, reads a whole table or sorts in a temporary tree (redix-api #232 R23,
D2): EXPLAIN QUERY PLAN for every query sqlc generated, its parameters unbound. A table read whole is a missing index only when the query
wants a few of its rows, so each line names the steps for a person to judge; json_each over a parameter is no stored table and is left out.
run.ps1 calls it while its server still holds the database.
    python -I plans.py <database> <redix-api's go-backend>"""

import re
import sqlite3
import sys
from pathlib import Path

database, backend = sys.argv[1], Path(sys.argv[2])
generated = (backend / 'internal' / 'db' / 'store' / 'queries.sql.go').read_text(encoding='utf-8')
connection = sqlite3.connect(Path(database).as_uri() + '?mode=ro', uri=True)
# The server's own collation orders names as a person reads them; any order plans the same.
connection.create_collation('names', lambda left, right: (left > right) - (left < right))
queries = re.findall(r'const \w+ = `-- name: (\w+) :\w+\n(.*?)`', generated, re.S)
flagged = 0
for name, sql in queries:
    parameters = max([int(number) for number in re.findall(r'\?(\d+)', sql)] + [len(re.findall(r'\?(?!\d)', sql))])
    steps = [row[3] for row in connection.execute('EXPLAIN QUERY PLAN ' + sql, [None] * parameters)]
    wide = [step for step in steps if re.match(r'SCAN (?!CONSTANT ROW)(?!.* VIRTUAL TABLE)|USE TEMP B-TREE', step)]
    if wide:
        flagged += 1
        print(f'{name}: {"; ".join(wide)}')
print(f'{flagged} of {len(queries)} queries read a whole table or sort in a temporary tree')
