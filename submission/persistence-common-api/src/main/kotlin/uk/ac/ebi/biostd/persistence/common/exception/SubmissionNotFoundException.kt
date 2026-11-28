package uk.ac.ebi.biostd.persistence.common.exception

class SubmissionNotFoundException(accNo: String) : RuntimeException("The submission '$accNo' was not found")
