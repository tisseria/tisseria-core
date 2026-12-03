package com.tisseria.iam.domain.exception

class IamException(
    val code: IamErrorCode,
    override val message: String,
) : RuntimeException(message)