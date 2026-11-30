package uk.ac.ebi.biostd.notifications.exception

class InvalidResponseException : RuntimeException("RT server has given a null response")

class InvalidTicketIdException : RuntimeException("Ticket id not found in the response")
