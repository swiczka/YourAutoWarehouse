// Azure infrastructure for YourAutoWarehouse. Deploy into an existing resource group:
//   az deployment group create --resource-group rg-warehouse --template-file infra/main.bicep
//     --parameters adminSshPublicKey="<contents of your .pub file>"
// Done: network, VM. Next steps: Postgres + private DNS, Key Vault.

@description('Region - Azure for Students allows only a few, see AGENTS.md')
param location string = resourceGroup().location

@description('Prefix for every resource name')
param prefix string = 'warehouse'

@description('VM size - 2 vCPU / 8 GB, enough for kafka + 4 Spring apps + redis + caddy')
param vmSize string = 'Standard_B2as_v2'

@description('Admin user of the VM')
param adminUsername string = 'azureuser'

@description('Linux needs an admin login even though port 22 stays closed; a public key only, no password')
param adminSshPublicKey string

@description('Daily auto-shutdown (deallocate) in case the VM is left running, HHmm in Polish time')
param autoShutdownTime string = '2200'

var vnetAddressSpace = '10.0.0.0/16'
var vmSubnetPrefix = '10.0.1.0/24'
var dbSubnetPrefix = '10.0.2.0/24'
var vmName = '${prefix}-vm'
// unique per resource group, so the DNS name <label>.swedencentral.cloudapp.azure.com is free
var dnsLabel = '${prefix}-${uniqueString(resourceGroup().id)}'

// Firewall of the VM subnet. Azure's default rules already deny all other inbound traffic from the internet
// (port 22 included - deploys use az vm run-command, so SSH is never opened).
resource vmNsg 'Microsoft.Network/networkSecurityGroups@2026-03-01' = {
  name: '${prefix}-vm-nsg'
  location: location
  properties: {
    securityRules: [
      {
        name: 'allow-http-https'
        properties: {
          priority: 100
          direction: 'Inbound'
          access: 'Allow'
          protocol: 'Tcp'
          sourceAddressPrefix: 'Internet'
          sourcePortRange: '*'
          destinationAddressPrefix: '*'
          destinationPortRanges: ['80', '443']
        }
      }
    ]
  }
}

resource vnet 'Microsoft.Network/virtualNetworks@2026-03-01' = {
  name: '${prefix}-vnet'
  location: location
  properties: {
    addressSpace: {
      addressPrefixes: [vnetAddressSpace]
    }
    subnets: [
      {
        name: 'vm'
        properties: {
          addressPrefix: vmSubnetPrefix
          networkSecurityGroup: { id: vmNsg.id }
        }
      }
      {
        // private subnet reserved for Postgres Flexible Server (VNet integration) - no public endpoint
        name: 'db'
        properties: {
          addressPrefix: dbSubnetPrefix
          delegations: [
            {
              name: 'postgres'
              properties: { serviceName: 'Microsoft.DBforPostgreSQL/flexibleServers' }
            }
          ]
        }
      }
    ]
  }
}

// static public address with a DNS name - Caddy needs a domain to get a free HTTPS certificate later
resource publicIp 'Microsoft.Network/publicIPAddresses@2026-03-01' = {
  name: '${prefix}-ip'
  location: location
  sku: { name: 'Standard' }
  properties: {
    publicIPAllocationMethod: 'Static'
    dnsSettings: { domainNameLabel: dnsLabel }
  }
}

// network card of the VM: private address in the "vm" subnet + the public address above
resource nic 'Microsoft.Network/networkInterfaces@2026-03-01' = {
  name: '${prefix}-nic'
  location: location
  properties: {
    ipConfigurations: [
      {
        name: 'ipconfig'
        properties: {
          subnet: { id: vnet.properties.subnets[0].id }
          privateIPAllocationMethod: 'Dynamic'
          publicIPAddress: { id: publicIp.id }
        }
      }
    ]
  }
}

resource vm 'Microsoft.Compute/virtualMachines@2026-04-01' = {
  name: vmName
  location: location
  // own Azure identity of the VM (no password) - it will read secrets from Key Vault
  identity: { type: 'SystemAssigned' }
  properties: {
    hardwareProfile: { vmSize: vmSize }
    storageProfile: {
      imageReference: {
        publisher: 'Canonical'
        offer: 'ubuntu-24_04-lts'
        sku: 'server'
        version: 'latest'
      }
      osDisk: {
        createOption: 'FromImage'
        managedDisk: { storageAccountType: 'StandardSSD_LRS' }
        deleteOption: 'Delete' // deleting the VM also deletes its disk, so nothing is left behind and billed
      }
    }
    osProfile: {
      computerName: vmName
      adminUsername: adminUsername
      linuxConfiguration: {
        disablePasswordAuthentication: true
        ssh: {
          publicKeys: [
            {
              path: '/home/${adminUsername}/.ssh/authorized_keys'
              keyData: adminSshPublicKey
            }
          ]
        }
      }
      // cloud-init: runs once on the first boot and installs Docker with the compose plugin
      customData: base64(loadTextContent('cloud-init.yaml'))
    }
    networkProfile: {
      networkInterfaces: [
        {
          id: nic.id
          properties: { deleteOption: 'Delete' }
        }
      ]
    }
  }
}

// the name format "shutdown-computevm-<vm name>" is required by Azure
resource autoShutdown 'Microsoft.DevTestLab/schedules@2018-09-15' = {
  name: 'shutdown-computevm-${vmName}'
  location: location
  properties: {
    status: 'Enabled'
    taskType: 'ComputeVmShutdownTask'
    dailyRecurrence: { time: autoShutdownTime }
    timeZoneId: 'Central European Standard Time'
    targetResourceId: vm.id
  }
}

output vmSubnetId string = vnet.properties.subnets[0].id
output dbSubnetId string = vnet.properties.subnets[1].id
output publicFqdn string = publicIp.properties.dnsSettings.fqdn
output vmPrincipalId string = vm.identity.principalId
