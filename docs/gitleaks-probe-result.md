# Fictitious secret-gate experiment

This file is an inert result marker on the **lab-only** pull request.
The initial test commit introduced a fictitious detection marker and the
Gitleaks required check failed. A follow-up commit deleting the file
still failed, because a historical Git commit contained the marker.

The branch was then replaced by a clean commit from `main`. This file
contains no credential or detector value. The original failing run,
deletion-only run and clean rerun are linked in the local evidence pack.
Do not merge the test PR; this is a demonstration, not an application fix.

For a *real* exposed secret, revoke or rotate it immediately. Rewriting
one Git branch does not invalidate a credential or erase every hosted copy.
