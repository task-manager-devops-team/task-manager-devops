variable "docker_host" {
  type    = string
  default = "npipe:////./pipe/docker_engine"
}

variable "image_tag" {
  type    = string
  default = "sha-9939e3a4d20aab6e6f66f0d919fb9c4b2447432a"
}

variable "app_port" {
  type    = number
  default = 8381
}

variable "mail_port" {
  type    = number
  default = 8325
}

variable "db_password" {
  type      = string
  sensitive = true
}

variable "jwt_secret" {
  type      = string
  sensitive = true
}
