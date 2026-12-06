package com.github.chainoftrustlab.bootstrap.support;

import java.util.List;

/// A failure the operator can act on. Main prints its message, never a stack trace, and exits with 1.
///
/// Every message is here, grouped by where it happens. The factories take only the values that vary.
public final class Fail extends RuntimeException {
    private static final String RECREATE_HINT = """
            Agents keep the genesis and wallet of the ledger they started with: after a ledger rebuild,
            recreate the agents (./destroy.sh 03.agents && ./create.sh 03.agents) and run the bootstrap again.""";

    // configuration
    private static final String USAGE = """
            usage: java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
            with the admin API keys on stdin, as a JSON object by agent name: {"organization": "<key>", ...}
            """;
    private static final String MISSING_ADMIN_KEYS =
            "expected the admin API keys on stdin, as a JSON object by agent name\n%s";

    // HTTP and waiting
    private static final String INTERRUPTED = "interrupted";
    private static final String NOT_JSON = "expected JSON, got: %s";
    private static final String CALL_FAILED = "%s: %s failed (%d): %s";
    private static final String TIMEOUT = "timed out after %ds waiting for %s";

    // agents
    private static final String API_KEY_REJECTED =
            "%s: admin API rejected the API key (check admin_api_key in 03.agents/terraform.tfvars)";
    private static final String UNKNOWN_AGENT = "no '%s' agent in agent_secrets (03.agents/terraform.tfvars)";
    private static final String NO_PUBLIC_DID = "%s has no public DID";
    private static final String NO_ROLE_FOR_AGENT = "no role for agent '%s'";

    // ledger
    private static final String DID_NOT_ON_LEDGER = "%s DID %s not found on the ledger through the agent.\n%s";
    private static final String NO_SCHEMA_ID = "POST /schemas returned no schema_id: %s";
    private static final String CRED_DEF_FROM_PREVIOUS_LEDGER =
            "the %s wallet has a credential definition from a previous ledger.\n%s";
    private static final String CRED_DEF_KEY_NOT_IN_WALLET = """
            the credential definition is on the ledger, but its private key is not in the %s wallet
            (the agent was recreated while the ledger was kept). Rebuild the ledger and the agents together:
            ./destroy.sh 03.agents 02.ledger && ./create.sh 02.ledger 03.agents 04.bootstrap""";
    private static final String CRED_DEF_FAILED = "POST /credential-definitions failed (%d): %s";
    private static final String NO_CRED_DEF_ID = "POST /credential-definitions returned no id: %s";

    // credentials
    private static final String EXCHANGE_ABANDONED = "exchange with %s was abandoned (holder: %s, issuer: %s)";
    private static final String NO_CREDENTIAL_AFTER_EXCHANGE = "%s has no %s %s credential after the exchange";
    private static final String UNEXPECTED_VALUES = "%s with unexpected values: %s";

    // role registration
    private static final String ISSUER_DID_CHANGED = """
            04.bootstrap/ledger-ids.json had no or another issuer_did before this run, so the %1$s agent's \
            controller does not trust the organization yet.
            Run ./create.sh 03.agents, which replaces the %1$s agent with the new issuer_did, then run the \
            bootstrap again.""";
    private static final String ROLE_NOT_REGISTERED = """
            %1$s did not register the %2$s role of %3$s within %4$ds (%5$s).
            Check project-controller on the %1$s agent: \
            ssh ec2-user@%1$s.%6$s journalctl -u project-controller.
            It trusts the issuer_did that 04.bootstrap/ledger-ids.json had when ./create.sh 03.agents last \
            created the %1$s agent.""";

    // output
    private static final String WRITE_FAILED = "could not write %s: %s";

    private Fail(String message) {
        super(message);
    }

    // configuration

    public static Fail ofUsage() {
        return new Fail(USAGE);
    }

    /// the input holds the keys: the message never shows it
    public static Fail ofMissingAdminKeys() {
        return new Fail(MISSING_ADMIN_KEYS.formatted(USAGE));
    }

    // HTTP and waiting

    public static Fail ofInterrupted() {
        return new Fail(INTERRUPTED);
    }

    public static Fail ofNotJson(String body) {
        return new Fail(NOT_JSON.formatted(body));
    }

    /// @param call the method and the path, e.g. GET /connections
    public static Fail ofCallFailed(String api, String call, int status, String body) {
        return new Fail(CALL_FAILED.formatted(api, call, status, body));
    }

    public static Fail ofTimeout(int seconds, String what) {
        return new Fail(TIMEOUT.formatted(seconds, what));
    }

    // agents

    public static Fail ofApiKeyRejected(String agent) {
        return new Fail(API_KEY_REJECTED.formatted(agent));
    }

    public static Fail ofUnknownAgent(String agent) {
        return new Fail(UNKNOWN_AGENT.formatted(agent));
    }

    public static Fail ofNoPublicDid(String agent) {
        return new Fail(NO_PUBLIC_DID.formatted(agent));
    }

    public static Fail ofNoRoleForAgent(String agent) {
        return new Fail(NO_ROLE_FOR_AGENT.formatted(agent));
    }

    // ledger

    public static Fail ofDidNotOnLedger(String agent, Object did) {
        return new Fail(DID_NOT_ON_LEDGER.formatted(agent, did, RECREATE_HINT));
    }

    public static Fail ofNoSchemaId(Object response) {
        return new Fail(NO_SCHEMA_ID.formatted(response));
    }

    public static Fail ofCredDefFromPreviousLedger(String agent) {
        return new Fail(CRED_DEF_FROM_PREVIOUS_LEDGER.formatted(agent, RECREATE_HINT));
    }

    public static Fail ofCredDefKeyNotInWallet(String agent) {
        return new Fail(CRED_DEF_KEY_NOT_IN_WALLET.formatted(agent));
    }

    public static Fail ofCredDefFailed(int status, String body) {
        return new Fail(CRED_DEF_FAILED.formatted(status, body));
    }

    public static Fail ofNoCredDefId(String body) {
        return new Fail(NO_CRED_DEF_ID.formatted(body));
    }

    // credentials

    public static Fail ofExchangeAbandoned(String holder, String holderState, String issuerState) {
        return new Fail(EXCHANGE_ABANDONED.formatted(holder, holderState, issuerState));
    }

    /// @param format indy or ld_proof
    public static Fail ofNoCredentialAfterExchange(String holder, String format, String role) {
        return new Fail(NO_CREDENTIAL_AFTER_EXCHANGE.formatted(holder, format, role));
    }

    public static Fail ofUnexpectedValues(String what, List<String> problems) {
        return new Fail(UNEXPECTED_VALUES.formatted(what, String.join("; ", problems)));
    }

    // role registration

    public static Fail ofIssuerDidChanged(String projectAgent) {
        return new Fail(ISSUER_DID_CHANGED.formatted(projectAgent));
    }

    /// @param outcome what the newest presentation record says, e.g. "rejected: ..."
    public static Fail ofRoleNotRegistered(String projectAgent, String role, String agent, int seconds,
            String outcome, String agentsDomain) {
        return new Fail(ROLE_NOT_REGISTERED.formatted(projectAgent, role, agent, seconds, outcome, agentsDomain));
    }

    // output

    public static Fail ofWriteFailed(Object path, String reason) {
        return new Fail(WRITE_FAILED.formatted(path, reason));
    }
}
