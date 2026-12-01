# Original-project audit

Primary-source review performed on 2026-09-15. This fork is independent and will not send a pull request to the original repository.

## Repository status

- The [original repository](https://github.com/ascpial/MindustryAutoSync) is public, GPL-3.0, and currently warns users not to use the mod because newly explored sectors and schematics may not load safely.
- Its only published [v0.1 prerelease](https://github.com/ascpial/MindustryAutoSync/releases/tag/v0.1) has no attached assets. Therefore the installation report is not evidence of a Linux-only incompatibility: the public release lacks the JAR required by Mindustry's repository installer on any platform.
- The original author states in [issue #1](https://github.com/ascpial/MindustryAutoSync/issues/1#issuecomment-5460633623) that other bugs can break saves and that the mod would be removed from the mod explorer in the meantime.
- The original author repeats in [issue #3](https://github.com/ascpial/MindustryAutoSync/issues/3#issuecomment-5460645099) that other issues were not currently being fixed and that the mod would be removed from the explorer.

## Issues and pull requests

At the review date, the original repository has three open issues and one open pull request; no closed issue or merged pull request adds further public technical findings.

| Source | Public evidence | Relevance to this fork |
| --- | --- | --- |
| [Issue #1](https://github.com/ascpial/MindustryAutoSync/issues/1) | Mindustry on Linux reports that no JAR exists in the latest release. | Produce and audit one attached universal JAR. Keep Linux unpromised until runtime-tested; the reported blocker itself is release packaging, not a demonstrated Linux code defect. |
| [Issue #3](https://github.com/ascpial/MindustryAutoSync/issues/3) | Reports both the absent JAR and export continuing despite the option being disabled. | Every export entry point must honor the option; CI must build and retain the installable artifact. |
| [Issue #4](https://github.com/ascpial/MindustryAutoSync/issues/4) | “Investigate permission issues”; public details exist only on Discord. | No reproducible public root cause can be claimed. Keep folder-permission failures explicit, preserve the pending package, and test revoked Android SAF access. |
| [PR #2](https://github.com/ascpial/MindustryAutoSync/pull/2) | Updates old GitHub Actions versions for Node 24; remains open and unmerged. | This fork independently uses current checkout/setup-java/upload-artifact actions and runs the full verification task. |

## Additional observed risks

The original single-file, timestamp-based handoff can accept partially delivered data, depends on device clocks, and cannot represent lineage or simultaneous changes. It also replaces data after the game may already have loaded sector and save objects. The independent fork replaces these behaviors with committed generations, exact validation, explicit divergence handling, cold-start-only import, mandatory verified backup, and transactional recovery.

These are engineering conclusions from the original source and Mindustry lifecycle, not additional public upstream issue claims.

## Attribution and license

The original project was created by **ascpial** and is distributed under [GPL-3.0](https://github.com/ascpial/MindustryAutoSync/blob/0fac5eea3dacd377595529e9667cb4c959fd64d1/LICENSE). This fork retains the complete license, identifies itself as a modified independent fork, links the original project, credits its author, and will distribute corresponding source with any binary release.
