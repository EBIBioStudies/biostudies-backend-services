package uk.ac.ebi.biostd.submission.exceptions

class InvalidSubmissionException(message: String, val causes: List<Throwable>) : RuntimeException(message)
