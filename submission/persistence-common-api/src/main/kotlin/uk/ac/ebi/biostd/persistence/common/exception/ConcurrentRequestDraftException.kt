package uk.ac.ebi.biostd.persistence.common.exception

class ConcurrentRequestDraftException(
    accNo: String,
) : RuntimeException(
        "Request '$accNo' is being processed. Submission request draft operations are blocked.",
    )
