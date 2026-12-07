output "app_url" {
  value = "http://localhost:${var.app_port}"
}

output "mailhog_url" {
  value = "http://localhost:${var.mail_port}"
}
