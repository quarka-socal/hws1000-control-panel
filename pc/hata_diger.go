//go:build !windows

package main

import (
	"fmt"
	"os"
)

func olumcul(mesaj string) {
	fmt.Fprintln(os.Stderr, mesaj)
}
