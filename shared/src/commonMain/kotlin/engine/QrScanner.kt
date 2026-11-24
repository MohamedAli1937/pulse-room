package engine

interface QrScanner {
    fun scan(onResult: (String?) -> Unit)
}
