# BioStudies endpoint classification rollout

## Scope and decisions

The [endpoint inventory](biostudies-endpoint-inventory.xlsx) covers 97 Submission WebApp mappings and nine Scheduler API operations. The agreed override keeps authenticated `GET /auth/profile` Public, bringing the Submission WebApp totals to **59 Public and 38 Internal mappings**. All nine Scheduler operations are Internal. The 41 Framework routes, including Actuator and health endpoints, are outside this migration.

Prefix each Internal route with `/internal` relative to its application's HTTP root. Public routes keep their existing paths and application authorization. The EBI network restriction is delivered by the separate network project and must be active for each application's new paths at cutover.

The seven account POST operations listed in Stages 1–3 move to the Internal backend. Submission Tool retains its public account pages and forwards only the five migrated operations those pages use. The email-only `POST /auth/activate` and the provisioning endpoint `POST /auth/check-registration` are separate backend operations. The standalone CLI status command and `submit --await` use Internal endpoints after Stage 2 and require connectivity to the EBI-reachable backend. [Account controller](../../../submission/submission-webapp/src/main/kotlin/uk/ac/ebi/biostd/security/web/SecurityResource.kt) · [Submission Tool account routes](../../../../submission-tool/frontend/src/router.ts) · [CLI submission service](../../../client/bio-commandline/src/main/kotlin/uk/ac/ebi/biostd/client/cli/services/SubmissionService.kt)

## Implementation stages

Make one backend commit per stage. Where a stage spans Git repositories, pair the backend commit with the companion commits in those repositories and test them together as one release unit. Each stage must compile, pass `itest-fire` and pass its focused checks before starting the next. Preserve method, request binding, response formats and authorization as routes move. Update Spring Security matchers and client paths for the specific operations in each stage, since several controllers and clients serve routes that move at different times. [Submission WebApp security configuration](../../../submission/submission-webapp/src/main/kotlin/uk/ac/ebi/biostd/common/config/SecurityWebConfig.kt) · [Backend test and deploy jobs](../../../.gitlab-ci.yml)

### 1. Backend-only consumers and Scheduler

Move these 17 Submission WebApp mappings. The local audit found no callers for them in the other repositories. Reserve the CLI-facing routes for Stage 2 so those commands can be tested and released together.

| Method | Current Submission WebApp paths |
| --- | --- |
| POST | `/auth/activate` |
| POST | `/pmc/loadDbLinks`, `/pmc/loadLinks`, `/pmc/loadLinksRemotly` |
| POST | `/submissions/extended/re-trigger/{accNo}/{version}`, `/submissions/extended/refresh/{accNo}`, `/submissions/extended/reindex/{accNo}` |
| POST | `/submissions/extended/post-process`, `/submissions/extended/{accNo}/post-process`, `/submissions/extended/{accNo}/post-process/cleanup`, `/submissions/extended/{accNo}/post-process/doi`, `/submissions/extended/{accNo}/post-process/fallback-pagetab`, `/submissions/extended/{accNo}/post-process/inner-files`, `/submissions/extended/{accNo}/post-process/stats` |
| POST | `/stats/{type}/increment`, `/security/users/{email:.*}/migrate` |
| GET | `/security/users/{email:.*}/home-stats` |

Update the backend web client and the submission releaser task that calls the refresh endpoint. Publish the matching task artifact with the refreshed Submitter. Preserve the existing routes used by the CLI and the index service by changing the shared web client's route constants by operation. [Extended submission client](../../../client/bio-webclient/src/main/kotlin/uk/ac/ebi/biostd/client/api/ExtSubmissionClient.kt) · [Submission releaser service](../../../scheduler/tasks/submission-releaser-task/src/main/kotlin/uk/ac/ebi/biostd/scheduler/releaser/service/SubmissionReleaserService.kt)

Move the Scheduler's nine POST operations as part of this commit. Its daily schedule invokes services directly. The local audit found no Scheduler HTTP callers outside the service, so confirm deployed scripts, runbooks and access logs before cutover and update any callers found. [Daily scheduler](../../../scheduler/scheduler/src/main/kotlin/uk/ac/ebi/biostd/scheduler/scheduling/DailyScheduler.kt) · [Deployment cron entries](../../../../biostudies-secrets/cron-jobs)

| Scheduler controller | Target POST routes |
| --- | --- |
| [PMC importer](../../../scheduler/scheduler/src/main/kotlin/uk/ac/ebi/biostd/scheduler/pmc/importer/api/PmcImporterResource.kt) | `/internal/api/pmc/load/folder`, `/internal/api/pmc/process`, `/internal/api/pmc/submit`, `/internal/api/pmc/submit/{submissionId}` |
| [Exporter](../../../scheduler/scheduler/src/main/kotlin/uk/ac/ebi/biostd/scheduler/pmc/exporter/api/ExporterResource.kt) | `/internal/api/exporter/public`, `/internal/api/exporter/pmc`, `/internal/api/exporter/pmc/update-view` |
| [Submission releaser](../../../scheduler/scheduler/src/main/kotlin/uk/ac/ebi/biostd/scheduler/releaser/api/SubmissionReleaserResource.kt) | `/internal/api/releaser/release`, `/internal/api/releaser/notify` |

**Stage gate.** Verify the moved Submission WebApp routes, including refresh from the releaser task and multipart statistics increments. Run `:scheduler:scheduler:test` and check all nine HTTP mappings with stubbed job triggers. In dev or Beta, smoke-test one job per Scheduler family, verify the daily schedule and confirm the health probe responds. Deploy through `deployScheduler` with one active daily scheduler per environment to avoid duplicate jobs. [Deployment jobs](../../../ci/jobs.yml)

### 2. CLI and ArrayExpress integration tool

Move these 12 Submission WebApp mappings and update the corresponding web-client methods. Keep the CLI base URL at the Submission WebApp root so commands can call both Public and Internal routes.

| Method | Current Submission WebApp paths |
| --- | --- |
| POST | `/auth/check-registration` |
| GET | `/submissions/requests/{accNo}/{version}/status`, `/submissions/requests/{accNo}/{version}/errors` |
| GET | `/security/users/extended/{email:.*}`, `/cluster/job/{jobId}/status` |
| POST | `/files/user/upload/cluster`, `/submissions/extended/{accNo}/migrate/{target}`, `/submissions/extended/{accNo}/generate-doi` |
| POST | `/submissions/extended/transfer`, `/submissions/extended/transfer/email-update` |
| PUT | `/permissions` |
| POST | `/permissions/revoke` |

Publish the updated CLI and switch the ArrayExpress deployment to that artifact. Change `SIGNUP_URL` in the Beta and Prod configurations to `/internal/auth/check-registration` on the EBI-reachable origin. The Python caller reads this URL from configuration. Coordinate any ArrayExpress repo change needed to select the new CLI. [ArrayExpress signup caller](../../../../arrayexpress-integration-tool/common.py) · [Study importer](../../../../arrayexpress-integration-tool/pagetab_loader.py) · [Array design importer](../../../../arrayexpress-integration-tool/models/adf_converter.py) · [ArrayExpress deployment configuration](../../../../biostudies-secrets/arrayexpress-integration-tool)

Update `extUserUrl` in the submission event producers and verify that Submission Handlers follows the new URL. Cut over the Submitter, releaser and submission-task publishers that can emit this field. The `extTabUrl` read route moves in Stage 4. Account for queued notifications carrying the old `extUserUrl` before switching. [Submission message URLs](../../../commons/commons-model-extended/src/main/kotlin/uk/ac/ebi/biostd/extended/events/SubmissionMessage.kt) · [Releaser event producer](../../../scheduler/tasks/submission-releaser-task/src/main/kotlin/uk/ac/ebi/biostd/scheduler/releaser/service/EventsPublisherService.kt) · [Handlers notification listener](../../../submission/submission-handlers/src/main/kotlin/uk/ac/ebi/biostd/handlers/listeners/SubmissionNotificationsListener.kt)

**Stage gate.** Exercise CLI upload and status polling, `submit --await` with success and recorded errors, transfer and email update, DOI, migration and permissions. Smoke-test ArrayExpress signup for a missing owner, reload for an existing owner and submission through the new CLI. Verify notification delivery with the new `extUserUrl`.

### 3. Submission Tool account flows

Move these five Submission WebApp mappings and release the Submission Tool gateway changes in the same cutover.

| Method | Current Submission WebApp paths |
| --- | --- |
| POST | `/auth/register`, `/auth/activate/{activationKey}`, `/auth/retryact`, `/auth/password/reset`, `/auth/password/change` |

Keep each public browser-facing `/api/auth/…` path. Add method- and path-specific gateway rules that forward these five operations to `/internal/auth/…` on the EBI-reachable backend. Keep the existing instance-key injection for registration, resend and reset requests, and verify filter ordering with the rewrite. Update the deployed gateway configuration and the local Vite proxy. Explicitly match the keyed activation route so the plain activation handler is excluded from forwarding. [Account gateway filter](../../../../submission-tool/src/main/java/uk/ac/ebi/biostudies/submissiontool/AuthInstanceKeyInjectionFilter.java) · [Vite proxy](../../../../submission-tool/frontend/vite.config.js) · [Gateway deployment configuration source](../../../../submission-tool/.gitlab-ci.yml)

**Stage gate.** From outside EBI, test registration, activation from a mailed link, resend, reset request, password change, login and authenticated profile. Verify that the five approved gateway mappings reach the private upstream, direct calls to the retired backend paths are rejected and the public gateway does not forward arbitrary `/internal` paths.

### 4. RIBS, index service and BioStudies UI

Move the four extended-submission read mappings with the index service release.

| Method | Current Submission WebApp paths |
| --- | --- |
| GET | `/submissions/extended`, `/submissions/extended/{accNo}`, `/submissions/extended/{accNo}/fileList/{*path}`, `/submissions/extended/{accNo}/linkList/{*linkListName}` |

Update the backend's `extTabUrl`, serialized `filesUrl` and extended submission, file-list and link-list pagination links at the same cutover. Update the index service's by-accession and paginated fetches, file-list fallback and extracted-link callers. Preserve path encoding, query strings and the alternate backend port used by the indexer. Apply the prefix at the affected callers because the shared base URL also serves Public `GET /stats/views`. Release the Submitter, Handlers, index-service writer, reader and fallback, and the task artifacts that emit affected URLs. [Page mappers](../../../submission/submission-webapp/src/main/kotlin/uk/ac/ebi/biostd/submission/web/resources/ext/mapping) · [File-list serialization](../../../commons/commons-model-extended-serialization/src/main/kotlin/uk/ac/ebi/biostd/extended/serialization/serializers/ExtSectionSerializer.kt) · [Index file-list caller](../../../../biostudies-index-service/src/main/java/uk/ac/ebi/biostudies/index_service/index/FileListsIndexer.java) · [Extracted-link caller](../../../../biostudies-index-service/src/main/java/uk/ac/ebi/biostudies/index_service/index/extracted_links/ExtractedLinksFetcher.java)

RIBS uses the Public profile endpoint, and BioStudies UI reaches study and file APIs through RIBS. They are end-to-end verification targets for this stage. [RIBS profile client](../../../../ribs/src/main/java/uk/ac/ebi/biostudies/auth/UserSecurityService.java) · [BioStudies UI proxy](../../../../biostudies-ui/nginx.conf.template)

**Stage gate.** Verify single-submission and paged reads, nested file and link lists, new submission indexing, a genuine deletion, notification delivery and view counts. Verify public search, collections, study pages and files through RIBS and BioStudies UI, including authenticated private access and Prod fallback. **A stale event URL returning 404 can remove a valid accession from the index.** Drain or isolate events with the old `extTabUrl` before switching and verify that a stale route cannot be treated as a deletion. [Indexer event handling](../../../../biostudies-index-service/src/main/java/uk/ac/ebi/biostudies/index_service/index/SubmissionSyncListener.java)

## Repository impact

The audit covered all eight local checkouts under `~/EBI/repos`. Confirm effective CI configuration, deployed scripts and network routing during deployment preparation.

| Repository | Stage and impact |
| --- | --- |
| `biostudies-backend-services` | **1–4.** Controller, security, SDK, CLI, generated URL and task-artifact changes by stage. |
| `arrayexpress-integration-tool` | **2.** Deploy with the updated CLI and verify account provisioning against the environment's `SIGNUP_URL`. |
| `biostudies-secrets` | **2.** Update ArrayExpress environment configuration. Verify the Scheduler deployment cron and monitor URLs use the deployment and health contracts. [Cron jobs](../../../../biostudies-secrets/cron-jobs) · [Monitor targets](../../../../biostudies-secrets/monitor/instances.yml) |
| `submission-tool` | **3.** Release the five exact upstream gateway mappings. |
| `biostudies-index-service` | **4.** Update extended submission and list reads, generated URL handling and event processing. |
| `ribs` | **4.** Verify authentication, study and file access, including Prod fallback. |
| `biostudies-ui` | **4.** Verify browsing and file flows through RIBS. |
| `monitoring` | **Deployment verification.** Confirm existing service health probes, which are Framework routes. [Health check implementation](../../../../monitoring/backend/health_service.py) |

## Direct cutover and rollback

Deploy each tested stage as a coordinated release through **dev → Beta → Prod**. Before flipping traffic in an environment, stage the matching server and client artifacts and configuration, confirm network access to the new paths, and record the versions needed for rollback. Pause affected callers or producers during the switch where a mixed version would fail. For Stages 2 and 4, finish in-flight jobs that carry retiring URLs and drain the relevant queue or isolate pending work for regeneration through the normal event producers. Apply the same check to replayable and dead-letter messages. [Backend deployment jobs](../../../ci/jobs.yml)

At cutover, replace the moved mappings and switch their callers in the same window. Resume processing after verifying new routes from EBI, Public operations from outside EBI, and retirement of the old backend paths. Check the stage-specific flows, route failures, queues, indexing and notifications before promoting. Use `GET /collections` as the collection smoke test.

If a stage fails, pause the affected traffic, roll back that stage's backend and companion artifacts and configuration together, and keep its Internal traffic restricted at the network edge. Isolate messages generated with the now-unavailable URLs before resuming or regenerating affected work. Continue promotion after the stage checks pass again.

The OpenAPI follow-up should derive the public specification from the approved Public routes and include both audiences in the full specification. [Public API definition](../BioStudiesPublicAPI.yaml) · [Internal API definition](../BioStudiesInternalAPI.yaml)
