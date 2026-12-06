# bootstrap

Sets up the issuer and the role credentials of the chain of trust in the master thesis "Enhancing Software Supply
Chain Security Through Verifiable Identity Chains and Impersonation Prevention" (TU Berlin).

It is the controller of every ACA-Py 1.6.2 agent, through its admin API. It is idempotent: the private repository
`network` runs a pinned release of it after every rebuild (`./create.sh 04.bootstrap`).

Related: [project-controller](https://github.com/chain-of-trust-lab/project-controller), which registers the roles
this presents, and the [contexts](https://github.com/chain-of-trust-lab/contexts) of the role credential
([role/v1](https://chain-of-trust-lab.github.io/contexts/role/v1)).

## Usage

```shell
echo '{"organization": "<admin api key>", "maintainer": "...", ...}' |
  java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
```

Agent `<name>` is at `http://<name>.<domain>`. The admin API keys come on stdin, so they never show up in a process
list, and they are never printed. Needs Java 25 or later.

## Steps

`Main` runs five steps as a pipeline: each step takes what the one before returns. Existing connections and
credentials are reused, and an interrupted exchange is resumed. The calls are the [admin API methods](#admin-api).

1. **Startup** waits until the ledger and every agent answer.
   Calls: `LedgerAdmin.status()`, every agent's `server().status()`.
2. **LedgerSetup** registers the RoleCredential schema and credential definition through the organization agent, or
   reuses the ones on the current ledger. Writes `ledger-ids.json`.
   Calls (organization): `ledger().didVerkey`, `schemas().created / get / post`,
   `credentialDefinitions().created / get / post`.
3. **RoleIssuance** connects the organization to every agent and issues each its role credential, as AnonCreds and as
   W3C JSON-LD. It acts as an agent's controller when the agent does not accept and store credentials on its own.
   Writes `role-credentials.json`.
   Calls: organization `connections().get / delete`, `didExchange().createRequest`, `issueCredential().records /
   sendOffer`; holder `connections().get`, `credentials().get / w3c`, `server().statusConfig`,
   `issueCredential().records / sendRequest / store`.
4. **ProjectConnections** connects every issuing agent to the project agent. Writes `project-connections.json`.
   Calls: issuing agent `connections().get / delete`, `didExchange().createRequest`; project `connections().get`.
5. **RoleRegistration** answers project-controller's role request (present-proof v2) for every issuing agent, until
   the project agent holds the role.
   Calls: project `credentials().w3c`; issuing agent `credentials().w3c`, `presentProof().records /
   sendPresentation`.

| Agent | AnonCreds role | JSON-LD type |
|---|---|---|
| maintainer | Authorized Maintainer | Person |
| approver | Release Approver | Person |
| build | Builder | Stage |
| test | Tester | Stage |
| deliver | Publisher | Stage |
| deploy | Deploy Gate | Service |
| project | Release Custodian | Service |

## Code

```
Main            entry point: the steps as a pipeline
config/         options and the keys from stdin
domain/         Did, Role, ActorType, Vocabulary
api/http/       RestClient, Query, Response: used only by the admin clients
api/ledger/     LedgerAdmin
api/acapy/      AgentAdmin and its endpoint groups (admin/), the records ACA-Py answers with (dto/)
steps/          the steps, Context, Stage, and their helpers Connector, CredentialExchange, RoleCredentials
output/         one class per JSON file written
support/        Json, Wait, Check, Fail (every failure message)
```

### Admin API

`AgentAdmin` has one group per path prefix and one method per endpoint. A method is named after the rest of its path,
or after the HTTP method when the path has no name of its own. No path is written anywhere else.

| Group | Method | Endpoint |
|---|---|---|
| `server()` | `status()` | `GET /status` |
| | `statusConfig()` | `GET /status/config` |
| `wallet()` | `didPublic()` | `GET /wallet/did/public` |
| `ledger()` | `didVerkey(did)` | `GET /ledger/did-verkey` |
| `schemas()` | `post(name, version, attributes)` | `POST /schemas` |
| | `created(issuerDid, name, version)` | `GET /schemas/created` |
| | `get(schemaId)` | `GET /schemas/{id}` |
| `credentialDefinitions()` | `post(schemaId, tag, supportRevocation)` | `POST /credential-definitions` |
| | `created(schemaId, issuerDid)` | `GET /credential-definitions/created` |
| | `get(credDefId)` | `GET /credential-definitions/{id}` |
| `connections()` | `get()`, `get(theirPublicDid)` | `GET /connections` |
| | `delete(connectionId)` | `DELETE /connections/{id}` |
| `didExchange()` | `createRequest(theirPublicDid, alias)` | `POST /didexchange/create-request` |
| `issueCredential()` | `sendOffer(offer)` | `POST /issue-credential-2.0/send-offer` |
| | `records(connectionId, role, threadId)` | `GET /issue-credential-2.0/records` |
| | `sendRequest(credExId)` | `POST /issue-credential-2.0/records/{id}/send-request` |
| | `store(credExId)` | `POST /issue-credential-2.0/records/{id}/store` |
| `presentProof()` | `records(role, connectionId, state)` | `GET /present-proof-2.0/records` |
| | `sendPresentation(presExId, presentation)` | `POST /present-proof-2.0/records/{id}/send-presentation` |
| `credentials()` | `get(wql)` | `GET /credentials` |
| | `w3c(subjectIds)` | `POST /credentials/w3c` |

`LedgerAdmin.status()` calls `GET /status` on the ledger's web server. Agents use wallet-type `askar`, so schemas and
credential definitions use the legacy endpoints, not `/anoncreds/*`.

## Build and test

```shell
./gradlew test       # unit tests, and the whole bootstrap against an in-process fake of the admin APIs
./gradlew fatJar     # build/libs/bootstrap.jar, reproducible: the same commit gives the same bytes
```

## Release

```shell
git tag vX.Y.Z && git push origin vX.Y.Z
```

The release workflow tests, builds and publishes `bootstrap.jar` and its `.sha256`. Then pin the version and sha256 in
`network/04.bootstrap/release.env`.

## License

[Apache License 2.0](LICENSE)
