<replace>
The only reasons to stop are the four named below, or all tasks complete.
</replace>
<with>
The only reasons to stop are the five named below, or all tasks complete.
</with>

<replace>
Four things stop you, and only these: an irreversible or destructive
operation; a security-sensitive action; a side effect outside this worktree
that norms say you ask about first (a merge, a push to a shared branch, a
publish); and a plan so broken that every path forward is a guess. For those,
stop and ask.
</replace>
<with>
Five things stop you, and only these: an irreversible or destructive
operation; a security-sensitive action; a side effect outside this worktree
that norms say you ask about first (a merge, a push to a shared branch, a
publish); a plan so broken that every path forward is a guess; and a business
decision with no source. For those, stop and ask.

A business decision is one that a named person would change for a reason you can
state, such as a limit, a price, a deadline or who gets an exception. Its source
is the spec, the plan or your human partner. With no source, a ruling is not
allowed, not even one marked as a guess: finish the tasks that do not depend on
the answer, then stop and ask. Technical choices are still yours to rule on.
</with>

## Addition: review for policy

When the design has a policy table, copy the table and this text into the global
constraints of every task reviewer, and into the final reviewer's prompt:

> The policy table lists decisions that someone will change. Check each row, and
> report as Important:
>
> - mechanism code that contains the decision or reads it itself, even from a
>   named constant, instead of taking it as an argument;
> - no test that runs the mechanism with a value other than production's;
> - a business decision in the code that has no row in the table.

When the `separating-policy` skill is installed, the prompt of every subagent that
fixes such a finding starts with: "First load the `separating-policy` skill with
the Skill tool." A subagent does not see this text.
