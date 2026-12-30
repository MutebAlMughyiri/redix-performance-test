// Copyright 2026 Tech Details. All rights reserved.
// Use of this file is governed by the LICENSE file at the root of this repository.

package redix.performance;

/**
 * People importing a project file of Redix.ENTRIES approved purchases, each time into a new project of their own, as the app imports one: what the
 * file would add first, then the file (UC-071). Until now the import was only each run's setup, one sample a run (redix-api #232 step 9). The BRS
 * names no time for an import, so it carries only the load's own mark: no request may fail.
 */
public class ImportSimulation extends SteadyLoad {
    {
        load(people("people importing a project file", Redix.newProject().exec(Redix.importOf(Redix.ENTRIES, "ask what the project file would add", "?preview=true"),
                Redix.importOf(Redix.ENTRIES, "import the project file", ""))));
    }
}
