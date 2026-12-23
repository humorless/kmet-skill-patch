## Addition: keep policy out of mechanism

For every task that uses a decision from the design's policy table, write these
into the task itself, not only under Global Constraints: before Superpowers 7.1,
an implementer does not see those.

- The mechanism takes the policy as an argument (data or a function). It does
  not contain the production value.
- A mechanism test uses at least two policies that both differ from production.
  If production retries 3 times, test with 2 and 5. A hard-coded value must
  fail this test.
- The production policy lives in one place and has its own test.
- "If you need a business decision that is not in this task, report
  NEEDS_CONTEXT, or ask if you work alone. Do not choose one."

Passing policy in is not over-engineering when the table names who would change
it. Do not add parameters for anything else, and do not extract a separate
module or library until a second use exists.
